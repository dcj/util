;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns util.ddl-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [util.ddl :as sut]))

(deftest text-columns-pairs-each-with-text
  (is (= [[:a :text] [:b :text]] (sut/text-columns [:a :b])))
  (is (= [] (sut/text-columns []))))

(deftest tbd-columns-wraps-each
  (is (= [[:a] [:b]] (sut/tbd-columns [:a :b]))))

(deftest default-column-datatypes-maps-the-specifiers
  (is (= "text" (sut/default-column-datatypes :text)))
  (is (= "serial primary key" (sut/default-column-datatypes :serial-pk)))
  (is (= "timestamp(6) NOT NULL DEFAULT now()" (sut/default-column-datatypes :timestamp-now)))
  (testing "an unknown specifier throws rather than emitting a column with no type"
    (is (thrown? IllegalArgumentException
                 (sut/default-column-datatypes :no-such-type)))))

(deftest create-table-prints-ddl
  (testing "these functions print to *out* and return nil"
    (let [ddl (with-out-str
                (sut/create-table {:schema "public"
                                   :table "widget"
                                   :owner "postgres"
                                   :columns [{:column :id :column-data-type :serial-pk}
                                             {:column :name :column-data-type :text}]}))]
      (is (str/includes? ddl "CREATE TABLE public.widget ("))
      (is (str/includes? ddl "id serial primary key,"))
      (testing "the last column carries no trailing comma, which PostgreSQL rejects"
        (is (str/includes? ddl "name text\n"))
        (is (not (str/includes? ddl "name text,"))))
      (is (str/includes? ddl "ALTER TABLE \"public\".\"widget\" OWNER TO \"postgres\";")))))

(deftest create-table-without-an-owner
  (let [ddl (with-out-str
              (sut/create-table {:schema "public" :table "widget" :owner nil :columns []}))]
    (is (str/includes? ddl ");"))
    (is (not (str/includes? ddl "OWNER TO")))))

(deftest create-table-column-takes-a-custom-datatype-fn
  (let [ddl (with-out-str
              (sut/create-table-column {:column :geom :column-data-type :geography}
                                       ","
                                       {:geography "geography(Point,4326)"}))]
    (is (str/includes? ddl "geom geography(Point,4326),"))))
