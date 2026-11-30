(ns util.time.zdt
  "Utilities for dealing with ZonedDateTime"
  (:require [tick.core :as t]
            [tick.alpha.interval :as t.i]
            [tick.timezone]))


(defn now
  ([]
   (now "UTC"))
  ([tz]
   (t/in (t/now) tz)))


(defn ->ems
  [x]
  (->> x
       t/instant
       (t.i/new-interval (t/epoch))
       t/duration
       t/millis))


(defn ->es
  [x]
  (->> x
       t/instant
       (t.i/new-interval (t/epoch))
       t/duration
       t/seconds))


(defn ems->
  ([x]
   (ems-> "UTC" x))
  ([tz x]
   (-> x
       t/instant
       (t/in tz))))


(defn es->
  ([x]
   (es-> "UTC" x))
  ([tz x]
   (ems-> tz (* x 1000))))


(defn iso8601->
  [s]
  (t/zoned-date-time s))


(defn create-date-time
  [tz year month day hour minutes & seconds-plus]
  (-> (t/new-date year month day)
      (t/at (apply t/new-time (concat (list hour minutes) seconds-plus)))
      (t/in tz)))


(defn start-of-day
  ([year month day]
   (start-of-day "UTC" year month day))
  ([tz year month day]
   (create-date-time tz year month day 0 0)))


(defn end-of-day
  ([year month day]
   (end-of-day "UTC" year month day))
  ([tz year month day]
   (create-date-time tz year month day 23 59 59)))


(defn is-a?
  [x]
  (= java.time.ZonedDateTime (type x)))


;; The render direction, counterpart to iso8601->.
;;
;; ZonedDateTime/toString is not usable for storage or for keys. It appends the
;; bracketed zone id, giving 2019-12-15T17:22Z[UTC], which PostgreSQL cannot
;; cast; it drops zero seconds, so width varies with the value; and pr-str of a
;; ZonedDateTime embeds an object hash code, so anything digested over it changes
;; between JVM runs. ->iso8601 is fixed-width, UTC, suffix-free and stable.

(def ^:private iso8601-formatter
  (-> (java.time.format.DateTimeFormatter/ofPattern "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
      (.withZone java.time.ZoneOffset/UTC)))


(def iso8601-pattern
  ;; Anchored and full-width on purpose: a looser pattern fires on a value that
  ;; merely CONTAINS a timestamp, and SWIM's own gufi is
  ;; us.fdps.2021-06-06T12:01:38Z.000/11/100.
  #"\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}Z")


(defn ->iso8601
  "A ZonedDateTime, Instant or OffsetDateTime as a fixed-width UTC instant:
  yyyy-MM-ddTHH:mm:ss.SSSZ, 24 characters, always millis, no zone suffix."
  [x]
  (when x
    (.format iso8601-formatter
             (if (instance? java.time.Instant x) x (java.time.Instant/from x)))))


(defn iso8601?
  "Whether s is exactly what ->iso8601 produces."
  [s]
  (boolean (and (string? s) (re-matches iso8601-pattern s))))
