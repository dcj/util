;; SPDX-FileCopyrightText: 2026 Clark Communications Corporation
;; SPDX-License-Identifier: EPL-1.0

(ns build
  "Build and publish com.dcj/util-time. The machinery is in monorepo.build."
  (:refer-clojure :exclude [test])
  (:require [monorepo.build :as mb]))

(def ^:private config
  {:lib 'com.dcj/util-time
   :version "2.4.0"
   :description "ZonedDateTime utilities: a zone always comes from an argument, never from the host"
   :subdir "time"})

(defn test    [opts] (mb/test    (merge config opts)))
(defn ci      [opts] (mb/ci      (merge config opts)))
(defn install [opts] (mb/install (merge config opts)))
(defn tag     [opts] (mb/tag     (merge config opts)))
(defn deploy  [opts] (mb/deploy  (merge config opts)))
(defn release [opts] (mb/release (merge config opts)))
