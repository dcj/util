;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns util.config-test
  (:require [clojure.test :refer [deftest is testing]]
            [environ.core :as environ]
            [util.config :as sut]))

(defmacro ^:private with-env
  "environ reads its map once at load time, so a test redefines that var
   rather than the process environment, which Java cannot change anyway."
  [m & body]
  `(with-redefs [environ/env ~m] ~@body))

(deftest env-var-defined?-is-presence-not-truth
  (with-env {:present "x" :blank "" :explicit-false "false"}
    (is (true? (sut/env-var-defined? :present)))
    (is (true? (sut/env-var-defined? :blank)) "an empty string is still defined")
    (is (true? (sut/env-var-defined? :explicit-false)))
    (is (false? (sut/env-var-defined? :absent)))))

(deftest get-env-var-converts-the-four-boolean-spellings
  (with-env {:t "true" :T "TRUE" :f "false" :F "FALSE" :other "yes" :n "5432"}
    (is (true?  (sut/get-env-var :t)))
    (is (true?  (sut/get-env-var :T)))
    (is (false? (sut/get-env-var :f)))
    (is (false? (sut/get-env-var :F)))
    (testing "everything else is returned as the string environ gave"
      (is (= "yes"  (sut/get-env-var :other)))
      (is (= "5432" (sut/get-env-var :n))))))

(deftest get-env-var-not-found
  (with-env {}
    (is (nil? (sut/get-env-var :absent)))
    (is (= "fallback" (sut/get-env-var :absent "fallback")))))

(deftest resolve-env-var-values-replaces-only-keywords
  (with-env {:db-host "db.example.com" :db-port "5432"}
    (is (= {:host "db.example.com" :port "5432" :timeout 30 :name "literal"}
           (sut/resolve-env-var-values
            {:host :db-host :port :db-port :timeout 30 :name "literal"})))
    (testing "a keyword with no environment entry becomes nil"
      (is (= {:x nil} (sut/resolve-env-var-values {:x :no-such-var}))))))

(deftest get-edn-file-from-env-var
  (let [f (doto (java.io.File/createTempFile "util-config-test" ".edn") .deleteOnExit)]
    (spit f (pr-str {:a 1 :b [2 3]}))
    (with-env {:cfg (.getPath f)}
      (is (= {:a 1 :b [2 3]} (sut/get-edn-file-from-env-var :cfg))))))

(deftest resolve-env-var-values-does-not-convert-booleans
  (testing "it looks up through environ directly, not through get-env-var, so
            the four boolean spellings stay strings here"
    (with-env {:flag "true" :n "2"}
      (is (= {:a "true" :b "2"} (sut/resolve-env-var-values {:a :flag :b :n})))
      (is (true? (sut/get-env-var :flag))
          "the same variable through get-env-var IS converted"))))

(deftest get-edn-file-from-env-var-throws-when-undefined
  (with-env {}
    (is (thrown-with-msg? IllegalArgumentException #"Cannot open <nil> as a Reader"
                          (sut/get-edn-file-from-env-var :no-such-var)))))
