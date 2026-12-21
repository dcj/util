;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns util.json-test
  (:require [cheshire.core :as cheshire]
            [clojure.test :refer [deftest is testing]]
            [inet.data.dns :as dns]
            [inet.data.ip :as ip]
            [util.json :as sut]
            [util.time.zdt :as zdt]))

(deftest edn-round-trip
  (let [v {:a 1 :b [2 3] :c {:d "e"}}]
    (is (= v (sut/->edn (sut/->json v))))
    (testing "string keys when keywordize? is false"
      (is (= {"a" 1} (sut/->edn (sut/->json {:a 1}) false))))))

(deftest ->json-pretty-prints-by-default
  (is (re-find #"\n" (sut/->json {:a 1 :b 2})))
  (testing "the pretty? flag comes FIRST in the two-arity, which reads backwards"
    (is (not (re-find #"\n" (sut/->json false {:a 1 :b 2}))))))

(deftest file-round-trip
  (let [f (doto (java.io.File/createTempFile "util-json-test" ".json") .deleteOnExit)
        v {:a 1 :b [2 3]}]
    (sut/->file v f)
    (is (= v (sut/file->edn f)))
    (testing "not pretty-printed on request"
      (sut/->file v f false)
      (is (= v (sut/file->edn f)))
      (is (not (re-find #"\n" (slurp f)))))))

(deftest zoned-date-time-renders-as-fixed-width-iso8601
  (let [z (zdt/create-date-time "UTC" 2026 12 20 17 22)]
    (is (= (str "{\"t\":\"" (zdt/->iso8601 z) "\"}")
           (cheshire/generate-string {:t z})))
    (testing "always 24 characters, so the strings sort against each other"
      (is (= 24 (count (zdt/->iso8601 z)))))))

(deftest local-date-renders-as-its-own-string
  (is (= "{\"d\":\"2026-12-20\"}"
         (cheshire/generate-string {:d (java.time.LocalDate/of 2026 12 20)}))))

(deftest inet-data-types-render-as-strings
  (testing "the encoders these requires exist for"
    (is (= "{\"ip\":\"10.0.0.1\"}"
           (cheshire/generate-string {:ip (ip/address "10.0.0.1")})))
    (is (= "{\"net\":\"10.0.0.0/8\"}"
           (cheshire/generate-string {:net (ip/network "10.0.0.0/8")})))
    (is (= "{\"d\":\"example.com\"}"
           (cheshire/generate-string {:d (dns/domain "example.com")})))))
