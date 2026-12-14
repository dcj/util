(ns build
  "Build and publish com.dcj.util/time.

  REPLACES depstar 2.1.303, which carried the version in an alias key rather
  than anywhere a program could read it, and whose :deploy was aimed at
  acn-snapshots so it could not cut a release at all.

  THIS LIBRARY HAD NEVER BEEN RELEASED. There are no tags in the repository, and
  the artifact every consumer resolved was a jar built 2022-04-25 that had since
  diverged from its own source: the tick 1.0 migration and the iso8601 render
  direction were both in src and in nothing anyone could resolve.

  THE TREE IS A MONOREPO, so every guard here scopes itself to this directory.
  The sibling libraries are Leiningen-era and have work in flight; a check that
  refused a dirty tree repository-wide would refuse every release."
  (:refer-clojure :exclude [test])
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.tools.build.api :as b]
            [deps-deploy.deps-deploy :as dd])
  (:import (java.util.zip ZipFile)))

(def lib 'com.dcj.util/time)

;; THE ONE PLACE. The jar, the pom, the install coordinate and the tag all read
;; it from here.
;;
;; 2.0.0 and not 1.5.0 because the util.time namespace was REMOVED, which is
;; breaking whatever its usage. The consumers that required it pin 1.0.4 and
;; were last touched between 2012 and 2014, so nothing live is affected, but the
;; version is where a consumer finds that out.
(def version
  "2.3.0.

  `util.time.interval` gains a DATE path: `date-interval`, `closed-date`,
  `half-open-date` and the `date?` predicate, and `relation` now answers for two
  date intervals where it threw before.

  A MINOR BUMP, because the additions are additive and the one behavior change
  replaces a throw with a clearer throw: `interval` given a LocalDate raised
  tick's \"No implementation of method: :instant of protocol: IConversion\",
  which names the mechanism rather than the mistake, and now raises an ex-info
  pointing at `date-interval`.

  WHAT WAS MISSING AND WHY IT MATTERED. `interval` normalizes every bound through
  `t/instant`, so it was a constructor for instants only: a tstzrange, not a
  daterange. The private comparison helper did the same, so construction AND
  comparison failed for one reason. A consumer holding a daterange could decode
  it to an Interval, through a decoder that bypasses these constructors, and then
  not compare it, which is the whole purpose of the type. Found by
  org.aircraft-noise/definitions and swim-data while deciding whether five
  validity-ranged registry columns could be typed as Interval; they could be
  read and not used."
  "2.3.0")

(def ^:private class-dir "target/classes")
(def ^:private basis (delay (b/create-basis {:project "deps.edn"})))
(def ^:private jar-file (format "target/%s-%s.jar" (name lib) version))

(def ^:private description
  "ZonedDateTime utilities: a zone always comes from an argument, never from the host.")

(defn- git
  "Run git and return its stdout, trimmed.

  Reports a failure rather than hiding it: b/process leaves :out nil when the
  command fails, and trimming that threw a NullPointerException naming this
  function instead of the git error, which is the kind of diagnostic that sends
  you looking in the wrong place."
  [& args]
  (let [{:keys [exit out err]} (b/process {:command-args (into ["git"] args)
                                           :out :capture :err :capture})]
    (when-not (zero? exit)
      (throw (ex-info (str "git " (str/join " " args) " failed: "
                           (str/trim (or err out "")))
                      {:args (vec args) :exit exit :err err})))
    (str/trim (or out ""))))

(defn- refuse
  [msg data]
  (throw (ex-info (str "refusing to deploy: " msg) data)))

(defn test
  "Run the tests."
  [opts]
  (let [{:keys [exit]} (b/process {:command-args ["clojure" "-M:test"]})]
    (when-not (zero? exit)
      (throw (ex-info "tests failed" {:exit exit}))))
  opts)

(defn- write-pom!
  []
  (b/write-pom {:class-dir class-dir
                :lib       lib
                :version   version
                :basis     @basis
                :src-dirs  ["src"]
                :pom-data  [[:description description]
                            [:licenses
                             [:license
                              [:name "Eclipse Public License 1.0"]
                              [:url "https://opensource.org/license/epl-1-0/"]]]]}))

(def ^:private pom-entry
  (format "META-INF/maven/%s/%s/pom.xml" (namespace lib) (name lib)))

(defn- check-jar!
  "The artifact carries the source and a pom at the coordinate we claim.

  Checks the jar rather than the steps that produced it: a copy that silently
  skipped would otherwise pass every build-time assertion."
  []
  (with-open [z (ZipFile. (io/file jar-file))]
    (doseq [entry [pom-entry "util/time/zdt.clj"]]
      (when-not (.getEntry z entry)
        (refuse (str jar-file " carries no " entry) {:entry entry :jar jar-file})))
    ;; The namespace this release removes must not be back by way of a stale
    ;; target/classes, which is the failure mode of a copy-based build.
    (when (.getEntry z "util/time.clj")
      (refuse (str jar-file " still carries util/time.clj, which this version removes. "
                   "Delete target/ and rebuild.")
              {:jar jar-file}))))

(defn ci
  "Test, then build the jar, then check the jar."
  [opts]
  (test opts)
  (b/delete {:path "target"})
  (write-pom!)
  (b/copy-dir {:src-dirs ["src" "resources"] :target-dir class-dir})
  (b/jar {:class-dir class-dir :jar-file jar-file})
  (check-jar!)
  (println "built" jar-file)
  (assoc opts :jar-file jar-file))

(defn- snapshot? [] (str/ends-with? version "-SNAPSHOT"))

(defn- check-deployable!
  "Refuse unless the artifact corresponds to this commit.

  Scoped to this directory, because the repository holds twenty sibling
  libraries and their work in progress is none of this release's business."
  []
  ;; A TRACKED change anywhere here changes the artifact: deps.edn becomes the
  ;; pom's dependency list, and build.clj sets the version. An UNTRACKED file
  ;; outside src/ and resources/ cannot reach the jar, so it is not grounds to
  ;; refuse: this directory carries an OLD/ of Leiningen leftovers.
  (let [tracked (->> (str/split-lines (git "status" "--porcelain" "--" "."))
                     (remove str/blank?)
                     (remove #(str/starts-with? % "??")))]
    (when (seq tracked)
      (refuse (str "this directory has uncommitted changes to tracked files, so the "
                   "artifact would not correspond to any commit: " (pr-str (vec tracked)))
              {:dirty (vec tracked)})))
  ;; src/ and resources/ are copied whole, and git reports neither ignored nor
  ;; untracked files by default, so a stray there would ride into the jar
  ;; unnoticed. A stale pom.xml did exactly that: gitignored, it became
  ;; write-pom's template and silently discarded the pom data supplied here.
  (let [strays (->> (str/split-lines
                     (git "status" "--porcelain" "--ignored" "-uall" "--" "src" "resources"))
                    (remove str/blank?))]
    (when (seq strays)
      (refuse (str "src/ or resources/ holds untracked or ignored file(s), and the jar "
                   "packs those whole: " (pr-str (vec strays)))
              {:strays (vec strays)})))
  ;; acn-releases ACCEPTS a re-deploy of an existing release and replaces it
  ;; silently, so the tag is what makes a published version identifiable after
  ;; the fact.
  (when-not (snapshot?)
    (let [tag (str "v" version)]
      (when (str/blank? (git "tag" "-l" tag))
        (refuse (str "no tag " tag ". Run `clojure -T:build tag` first, so the "
                     "published artifact can be traced to a commit.")
                {:tag tag}))
      (when-not (= (git "rev-parse" "HEAD") (git "rev-list" "-n" "1" tag))
        (refuse (str tag " does not point at HEAD") {:tag tag})))))

(defn install
  "Install the jar into ~/.m2 under its pom coordinate."
  [opts]
  (let [{:keys [jar-file]} (ci opts)]
    (dd/deploy {:installer :local :artifact jar-file
                :pom-file (b/pom-path {:lib lib :class-dir class-dir})})
    opts))

(defn tag
  "Tag HEAD as this version."
  [opts]
  (when (snapshot?)
    (throw (ex-info (str "refusing to tag a snapshot: " version) {:version version})))
  (let [t    (str "v" version)
        head (git "rev-parse" "HEAD")]
    (if (str/blank? (git "tag" "-l" t))
      (do (git "tag" "-a" t "-m" (str (name lib) " " version))
          (println "tagged" t "at" (subs head 0 8)))
      ;; Idempotent where it already points here, and refuses where it does not:
      ;; moving a tag that has been published is how two different artifacts come
      ;; to claim one version.
      (if (= head (git "rev-list" "-n" "1" t))
        (println t "already points at" (subs head 0 8))
        (throw (ex-info (str t " exists and points elsewhere. Moving it would make the "
                             "published artifact untraceable.")
                        {:tag t :tag-commit (git "rev-list" "-n" "1" t) :head head}))))
    opts))

(defn deploy
  "Build, check, and publish to acn-releases, or acn-snapshots for a snapshot."
  [opts]
  (let [{:keys [jar-file]} (ci opts)]
    (check-deployable!)
    (dd/deploy {:installer :remote
                :sign-releases? false
                :artifact jar-file
                :repository (if (snapshot?) "acn-snapshots" "acn-releases")
                :pom-file (b/pom-path {:lib lib :class-dir class-dir})})
    (println "deployed" lib version)
    opts))
