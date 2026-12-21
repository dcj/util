;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns build
  "Build and publish com.dcj/util-ddl. The machinery is in monorepo.build."
  (:refer-clojure :exclude [test])
  (:require [monorepo.build :as mb]))

(def ^:private config
  {:lib 'com.dcj/util-ddl
   :version "1.1.0"
   :description "Generate PostgreSQL CREATE TABLE DDL from Clojure data"
   :subdir "ddl"})

(defn test    [opts] (mb/test    (merge config opts)))
(defn ci      [opts] (mb/ci      (merge config opts)))
(defn install [opts] (mb/install (merge config opts)))
(defn tag     [opts] (mb/tag     (merge config opts)))
(defn deploy  [opts] (mb/deploy  (merge config opts)))
(defn release [opts] (mb/release (merge config opts)))
