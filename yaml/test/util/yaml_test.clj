;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns util.yaml-test
  (:require [clojure.test :refer [deftest is testing]]
            [util.yaml :as sut]))

(deftest ->edn-parses-a-top-level-sequence
  (is (= [{:name "one"} {:name "two"}]
         (sut/->edn "- name: one\n- name: two\n"))))

(deftest nested-lists-become-vectors
  (testing "clj-yaml returns a lazy seq for a nested list; this returns a vector"
    (let [[m] (sut/->edn "- roles:\n    - web\n    - db\n")]
      (is (vector? (:roles m)))
      (is (= ["web" "db"] (:roles m))))))

(deftest ->yaml-writes-block-style
  (let [s (sut/->yaml {:a 1 :b [2 3]})]
    (is (string? s))
    (is (not (re-find #"\[" s)) "block style, so no flow-style brackets")))

(deftest file-round-trip
  (let [f (doto (java.io.File/createTempFile "util-yaml-test" ".yaml") .deleteOnExit)
        v [{:name "one"} {:name "two"}]]
    (sut/->file v f)
    (is (= v (sut/file->edn f)))))

(deftest list-file->edn-keywordizes
  (let [f (doto (java.io.File/createTempFile "util-yaml-list" ".yaml") .deleteOnExit)]
    (spit f "- web\n- db\n- cache\n")
    (is (= [:web :db :cache] (sut/list-file->edn f)))))
