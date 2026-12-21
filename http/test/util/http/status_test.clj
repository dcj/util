;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns util.http.status-test
  (:require [clojure.test :refer [deftest is testing]]
            [util.http.status :as sut]))

(deftest range-is-the-leading-digit
  (is (= 1 (sut/range 100)))
  (is (= 2 (sut/range 204)))
  (is (= 4 (sut/range 404)))
  (is (= 5 (sut/range 503))))

(deftest in-range?
  (is (true? (sut/in-range? 2 204)))
  (is (false? (sut/in-range? 2 404))))

(deftest lookups
  (is (= "Not Found" (sut/get-name 404)))
  (is (= "OK" (sut/get-name 200)))
  (is (string? (sut/get-description 404)))
  (is (= {:code 404 :name "Not Found" :description (sut/get-description 404)}
         (sut/get-code-name-description 404)))
  (testing "an unknown code is nil rather than an error"
    (is (nil? (sut/get-name 299)))))

(deftest the-table-is-self-consistent
  (testing "every entry carries both a name and a description"
    (doseq [[code {:keys [name description]}] sut/code->name-description-map]
      (is (string? name) (str code " has a name"))
      (is (string? description) (str code " has a description"))))
  (testing "every key is a three-digit status code"
    (doseq [code (keys sut/code->name-description-map)]
      (is (<= 100 code 599) (str code " is in the status-code range")))))
