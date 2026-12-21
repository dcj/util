;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns build
  "Build and publish com.dcj/util-json. The machinery is in monorepo.build."
  (:refer-clojure :exclude [test])
  (:require [monorepo.build :as mb]))

(def ^:private config
  {:lib 'com.dcj/util-json
   :version "1.1.0"
   :description "JSON conversion and I/O utilities, with encoders for java.time and inet.data types"
   :subdir "json"})

(defn test    [opts] (mb/test    (merge config opts)))
(defn ci      [opts] (mb/ci      (merge config opts)))
(defn install [opts] (mb/install (merge config opts)))
(defn tag     [opts] (mb/tag     (merge config opts)))
(defn deploy  [opts] (mb/deploy  (merge config opts)))
(defn release [opts] (mb/release (merge config opts)))
