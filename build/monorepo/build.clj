;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns monorepo.build
  "The build program every library in this repository shares.

  Each library's own `build.clj` supplies four values (`:lib`, `:version`,
  `:description`, `:subdir`) and delegates here, so the machinery below exists
  once rather than twenty times.

  TWO THINGS ARE MONOREPO-SPECIFIC and are the reason this is not the same
  program as a single-library repository's.

  The dirty-tree check is scoped to the library's own directory. A
  repository-wide check here would refuse every release, because work in any
  one sibling makes the tree dirty for all of them.

  Tags carry the artifact name: `util-edn/v1.1.0`, not `v1.1.0`. Twenty
  libraries versioned independently will reuse the same number, and an
  unqualified tag can only belong to one of them. The unqualified `v2.0.0`
  through `v2.3.0` tags predate this and are `time`'s."
  (:refer-clojure :exclude [test])
  (:require [build-provenance.write :as bp]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.tools.build.api :as b]
            [codox.md.build :as doc]
            [deps-deploy.deps-deploy :as dd])
  (:import [java.util.zip ZipFile]
           [javax.xml.parsers DocumentBuilderFactory]))

(def ^:private url "https://github.com/dcj/util")

(def ^:private class-dir "target/classes")

(defn- group [{:keys [lib]}] (namespace lib))
(defn- artifact [{:keys [lib]}] (name lib))

(defn- tag-name
  "`util-edn/v1.1.0`. See the namespace docstring for why it is qualified."
  [{:keys [version] :as cfg}]
  (str (artifact cfg) "/v" version))

(defn- snapshot? [{:keys [version]}] (str/ends-with? version "-SNAPSHOT"))

(defn- changelog-entry [cfg]
  (format "docs/%s/%s/guides/CHANGELOG.md" (group cfg) (artifact cfg)))

(def ^:private license-entry "META-INF/LICENSE")

(defn- pom-entry [cfg]
  (format "META-INF/maven/%s/%s/pom.xml" (group cfg) (artifact cfg)))

(defn- provenance-entry [cfg]
  (format "META-INF/%s/%s/build-provenance.edn" (group cfg) (artifact cfg)))

(defn- jar-file [{:keys [version] :as cfg}]
  (format "target/%s-%s.jar" (artifact cfg) version))

(defn- git
  "Run git and return its stdout, trimmed.

  Reports a failure rather than hiding it: a nil :out trimmed into a
  NullPointerException names this function instead of the git error, which is
  the kind of diagnostic that sends you looking in the wrong place."
  [& args]
  (let [{:keys [exit out err]} (apply shell/sh "git" args)]
    (when-not (zero? exit)
      (throw (ex-info (str "git " (str/join " " args) " failed: " (str/trim (or err "")))
                      {:args args :exit exit :err (str/trim (or err ""))})))
    (str/trim (or out ""))))

(defn- refuse [msg data]
  (throw (ex-info (str "REFUSING TO DEPLOY: " msg) data)))

;; ---------------------------------------------------------------------------
;; test
;; ---------------------------------------------------------------------------

(defn test
  "Run this library's tests, or report that it has none.

  Most of these libraries arrived without a test directory. That is a fact
  about the library and not a build failure, so it is printed rather than
  thrown; `ci` goes on to build the jar either way."
  [opts]
  (if-not (.isDirectory (io/file "test"))
    (println "No test/ directory: nothing to run.")
    (let [{:keys [exit]} (b/process {:command-args ["clojure" "-M:test"]})]
      (when-not (zero? exit)
        (throw (ex-info "tests failed" {:exit exit})))))
  opts)

;; ---------------------------------------------------------------------------
;; ci
;; ---------------------------------------------------------------------------

(defn- jar-opts
  [{:keys [lib version description] :as cfg}]
  (assoc cfg
         :jar-file (jar-file cfg)
         :url url
         :pom-data [[:description description]
                    [:url url]
                    [:licenses
                     [:license
                      [:name "Eclipse Public License 1.0"]
                      [:url "https://www.eclipse.org/legal/epl-v10.html"]]]]
         :scm {:tag (tag-name cfg)
               :url url}
         :basis (b/create-basis {:project "deps.edn"})
         :class-dir class-dir
         :target "target"
         :src-dirs ["src"]
         :lib lib
         :version version))

(defn- check-jar-entry!
  [{:keys [jar-file]} entry]
  (with-open [z (ZipFile. (io/file jar-file))]
    (when-not (.getEntry z entry)
      (throw (ex-info (str jar-file " lacks " entry)
                      {:jar-file jar-file :entry entry})))))

(defn- pom-project-children
  "The text of each direct child of the pom's <project>, by tag name."
  [in]
  (let [root (.getDocumentElement
              (.parse (.newDocumentBuilder (DocumentBuilderFactory/newInstance)) in))
        ^org.w3c.dom.NodeList nodes (.getChildNodes root)]
    (into {}
          (for [i (range (.getLength nodes))
                :let [n (.item nodes (int i))]
                :when (instance? org.w3c.dom.Element n)]
            [(.getTagName ^org.w3c.dom.Element n) (str/trim (.getTextContent n))]))))

(defn- check-jar-pom!
  "The jar's pom names the description and url that Clojars and cljdoc show.

  tools.build ignores top-level :description and :url, so they reach the pom
  only through :pom-data; checking the jar rather than the call that wrote it
  is what catches that."
  [{:keys [jar-file description] :as cfg}]
  (with-open [z (ZipFile. (io/file jar-file))]
    (let [e (.getEntry z (pom-entry cfg))
          children (when e (with-open [in (.getInputStream z e)] (pom-project-children in)))
          wanted {"description" description "url" url}
          missing (into [] (remove #(= (wanted %) (get children %))) (keys wanted))]
      (when (seq missing)
        (throw (ex-info (str jar-file " pom lacks " (str/join ", " missing))
                        {:jar-file jar-file :missing missing}))))))

(defn- jar-provenance
  "The build-provenance the jar carries, or nil when it carries none."
  [cfg jar]
  (let [f (io/file jar)]
    (when (.isFile f)
      (try
        (with-open [z (ZipFile. f)]
          (when-let [e (.getEntry z (provenance-entry cfg))]
            (with-open [in (.getInputStream z e)]
              (edn/read-string (slurp in)))))
        (catch Exception _ nil)))))

(defn- check-jar-provenance!
  [{:keys [jar-file] :as cfg}]
  (let [head (git "rev-parse" "HEAD")
        prov (jar-provenance cfg jar-file)]
    (when-not (= head (:commit prov))
      (throw (ex-info (str jar-file " carries no build-provenance naming HEAD " head)
                      {:jar-file jar-file :head head :provenance prov})))))

(defn ci
  "Test, build the jar, then check the jar itself rather than the steps that
  produced it: a copy that silently skipped passes every build-time assertion."
  [cfg]
  (test cfg)
  (b/delete {:path "target"})
  (let [{:keys [subdir description] :as opts} (jar-opts cfg)]
    (println "\nWriting pom.xml...")
    (b/write-pom opts)
    (println "\nGenerating API docs...")
    (doc/generate-docs {:lib (:lib opts)
                        :version (:version opts)
                        :description description
                        ;; {filepath} is relative to this library's directory,
                        ;; and GitHub's is relative to the repository root.
                        :source-uri (str url "/blob/{git-commit}/" subdir "/{filepath}#L{line}")})
    (b/copy-file {:src "CHANGELOG.md"
                  :target (str "target/doc-resources/" (changelog-entry opts))})
    (println "\nCopying source...")
    (b/copy-dir {:src-dirs ["resources" "src" "target/doc-resources"]
                 :target-dir class-dir})
    ;; One LICENSE at the repository root serves every library in it.
    (b/copy-file {:src "../LICENSE" :target (str class-dir "/" license-entry)})
    (println "\nWriting build provenance...")
    (bp/write! {:lib (:lib opts) :version (:version opts) :class-dir class-dir})
    (println "\nBuilding JAR...")
    (b/jar opts)
    (check-jar-entry! opts (changelog-entry opts))
    (check-jar-entry! opts license-entry)
    (check-jar-pom! opts)
    (check-jar-provenance! opts)
    (println "built" (:jar-file opts))
    opts))

;; ---------------------------------------------------------------------------
;; Release preconditions
;;
;; `deploy` publishes whatever is in target/ and does not build it. The
;; build-provenance embedded in the jar records the commit it was built from,
;; so each check below compares the artifact itself against HEAD.
;; ---------------------------------------------------------------------------

(defn- check-deployable!
  "Refuse unless this jar was built by `ci`, from THIS commit, on a clean
  library directory, at a version that is tagged."
  [{:keys [jar-file version] :as cfg}]
  (let [head (git "rev-parse" "HEAD")
        tag (tag-name cfg)
        prov (jar-provenance cfg jar-file)]
    (when (snapshot? cfg)
      (refuse (str "version is " version ". A snapshot is a work in progress, not a release.")
              {:version version}))
    ;; SCOPED TO THIS DIRECTORY. See the namespace docstring.
    (let [tracked (->> (str/split-lines (git "status" "--porcelain" "--" "."))
                       (remove str/blank?)
                       (remove #(str/starts-with? % "??")))]
      (when (seq tracked)
        (refuse (str "this library's directory has uncommitted changes to tracked files, "
                     "so the artifact would not correspond to any commit: " (pr-str (vec tracked)))
                {:dirty (vec tracked)})))
    ;; `ci` copies src/ and resources/ whole, and `git status --porcelain`
    ;; reports neither ignored nor untracked files by default, so a stray there
    ;; rides into the jar unnoticed. A stale gitignored pom.xml did exactly
    ;; that: it became write-pom's template and silently discarded the pom data
    ;; supplied above.
    (let [strays (->> (str/split-lines
                       (git "status" "--porcelain" "--ignored" "-uall" "--" "src" "resources"))
                      (remove str/blank?))]
      (when (seq strays)
        (refuse (str "src/ or resources/ holds untracked or ignored file(s), and the jar "
                     "packs those directories whole: " (pr-str (vec strays)))
                {:strays (vec strays)})))
    (when (str/blank? (git "tag" "-l" tag))
      (refuse (str "there is no tag " tag ". Run `clojure -T:build tag`, so the published "
                   "artifact can be traced back to a commit.")
              {:tag tag}))
    (when-not (= head (git "rev-parse" (str tag "^{commit}")))
      (refuse (str "tag " tag " does not point at HEAD. Tag the commit you are shipping.")
              {:tag tag :head head}))
    (when-not prov
      (refuse (str "no build-provenance in " jar-file ". Run `clojure -T:build ci` first; "
                   "`deploy` publishes what is already in target/.")
              {:jar-file jar-file}))
    (when-not (= version (:version prov))
      (refuse (str "the jar was built at version " (pr-str (:version prov))
                   " but this deploy is for " version ". target/ is stale; run `ci`.")
              {:jar (:version prov) :deploying version}))
    (when-not (= head (:commit prov))
      (refuse (str "the jar was built from commit " (:commit-abbreviated prov)
                   " but HEAD is " (subs head 0 7) ". target/ is stale; run `ci`.")
              {:jar-commit (:commit prov) :head head}))
    (when (:dirty prov)
      (refuse "the jar was built from a dirty tree, so its provenance names a commit it does not match."
              {:provenance prov}))
    (when (str/blank? (System/getenv "CLOJARS_PASSWORD"))
      (refuse "CLOJARS_PASSWORD is unset. Pass the group-scoped token rather than discovering this as a 401."
              {}))
    (println (str "\nPreconditions OK: " version " @ " (:commit-abbreviated prov)
                  ", tagged " tag ", clean, built by ci."))))

;; ---------------------------------------------------------------------------
;; install, tag, deploy, release
;; ---------------------------------------------------------------------------

(defn install
  "Install the jar into ~/.m2 under its pom coordinate."
  [cfg]
  (b/install (jar-opts cfg))
  cfg)

(defn tag
  "Tag HEAD as <artifact>/v<version>.

  Idempotent where the tag already points here, and refusing where it does
  not: moving a published tag is how two different artifacts come to claim one
  version."
  [cfg]
  (when (snapshot? cfg)
    (throw (ex-info (str "REFUSING TO TAG a snapshot: " (:version cfg)) {:version (:version cfg)})))
  (let [t (tag-name cfg)
        head (git "rev-parse" "HEAD")]
    (if (str/blank? (git "tag" "-l" t))
      (do (git "tag" "-a" t "-m" (str (artifact cfg) " " (:version cfg)))
          (println "tagged" t "at" (subs head 0 8)))
      (if (= head (git "rev-parse" (str t "^{commit}")))
        (println t "already points at" (subs head 0 8))
        (throw (ex-info (str t " exists and points elsewhere. Moving it would make the "
                             "published artifact untraceable.")
                        {:tag t :tag-commit (git "rev-parse" (str t "^{commit}")) :head head})))))
  cfg)

(defn deploy
  "Publish the jar in target/ to Clojars, after checking it is the one this
  commit built. Pass :force true to skip the checks."
  [cfg]
  (let [{:keys [jar-file] :as opts} (jar-opts cfg)]
    (when-not (:force cfg)
      (check-deployable! opts))
    (dd/deploy {:installer :remote
                :sign-releases? false
                :artifact (b/resolve-path jar-file)
                :pom-file (b/pom-path {:lib (:lib opts) :class-dir class-dir})})
    (println "deployed" (:lib opts) (:version opts)))
  cfg)

(defn release
  "Build and test with `ci`, verify the artifact, then `deploy` it."
  [cfg]
  (-> cfg ci (merge cfg) deploy))
