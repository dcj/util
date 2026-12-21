;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns util.edn-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is testing]]
            [util.edn :as sut])
  (:import [java.io StringWriter]))

(def ^:private sample
  {:a 1
   :b [2 3]
   :c {:nested #{:x :y}}
   :d "a string"
   :e nil})

(deftest ->edn-returns-a-string-with-no-writer
  (testing "nil and no-arg writer both produce a string"
    (is (string? (sut/->edn sample)))
    (is (string? (sut/->edn sample nil))))
  (testing "the string reads back as the value it was printed from"
    (is (= sample (edn/read-string (sut/->edn sample))))))

(deftest ->edn-writes-to-a-supplied-writer
  (let [w (StringWriter.)
        ret (sut/->edn sample w)]
    (is (= sample (edn/read-string (str w)))
        "the writer received the printed value")
    (is (nil? ret)
        "pprint/write returns nil when it wrote to a stream")))

(deftest file-round-trip
  (let [f (doto (java.io.File/createTempFile "util-edn-test" ".edn") .deleteOnExit)]
    (sut/->file sample f)
    (is (= sample (sut/file-> f)))
    (testing "a path string is accepted as well as a File"
      (is (= sample (sut/file-> (.getPath f)))))))

(deftest file->-does-not-evaluate
  (let [f (doto (java.io.File/createTempFile "util-edn-eval" ".edn") .deleteOnExit)]
    (spit f "#=(clojure.core/println \"evaluated\")")
    (is (thrown? RuntimeException (sut/file-> f))
        "edn/read-string refuses the eval reader rather than running it")))

(deftest empty-and-edge-values
  (doseq [v [{} [] #{} nil 0 "" :kw 'sym]]
    (let [f (doto (java.io.File/createTempFile "util-edn-edge" ".edn") .deleteOnExit)]
      (sut/->file v f)
      (is (= v (sut/file-> f)) (str "round trip of " (pr-str v))))))
