;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns util.http-test
  (:require [clojure.test :refer [deftest is testing]]
            [util.http :as sut]))

(deftest stringify-each-segment-kind
  (is (= "plain" (sut/stringify "plain")))
  (is (= "kw" (sut/stringify :kw)))
  (is (= "sym" (sut/stringify 'sym)))
  (is (= "42" (sut/stringify 42)))
  (is (= "kw" (sut/stringify :ns/kw)) "a qualified keyword reduces to its name"))

(deftest url-string-joins-segments
  (is (= "api/v1/flights/42" (sut/url-string [:api "v1" :flights 42])))
  (testing "a number no longer throws out of name, which is how an id arrives"
    (is (= "42" (sut/url-string [42]))))
  (testing "any sequential collection, not only a vector or list"
    (is (= "a/b" (sut/url-string '(:a :b))))
    (is (= "a/b" (sut/url-string (map identity [:a :b])))))
  (testing "a single segment is not a collection"
    (is (= "solo" (sut/url-string :solo)))
    (is (= "plain" (sut/url-string "plain"))))
  (is (= "" (sut/url-string []))))

(deftest response-map?-looks-for-a-status
  (is (= 200 (sut/response-map? {:status 200 :body "x"})))
  (is (false? (sut/response-map? {:body "x"})))
  (is (false? (sut/response-map? {}))))

(deftest get-header-times-selects-the-three-date-headers
  (is (= {:date "d" :expires "e" :last-modified "l"}
         (sut/get-header-times {:date "d" :expires "e" :last-modified "l"
                                :content-type "text/plain"})))
  (is (= {} (sut/get-header-times {:content-type "text/plain"}))))

(deftest add-parsed-header-times-parses-and-tolerates-garbage
  (let [parsed (sut/add-parsed-header-times {:date "Sun, 06 Nov 1994 08:49:37 GMT"})]
    (is (instance? java.util.Date (:date parsed))))
  (testing "an unparseable date becomes nil rather than throwing"
    (is (nil? (:date (sut/add-parsed-header-times {:date "not a date"}))))))
