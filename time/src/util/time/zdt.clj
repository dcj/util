(ns util.time.zdt
  "Utilities for dealing with ZonedDateTime"
  (:require [tick.core :as t]
            [tick.timezone]))


(defn now
  ([]
   (now "UTC"))
  ([tz]
   (t/in (t/now) tz)))


(defn ->ems
  "`x` as epoch milliseconds.

  Taken from the instant directly. Measuring an interval from the epoch instead
  THREW for anything before 1970, because an interval must run forwards:
  (->es (create-date-time \"UTC\" 1960 1 1 0 0)) raised \"Interval must span
  between two times, the first must be before the second\". `es->` accepted
  those same negative values, so the round trip was asymmetric."
  [x]
  (.toEpochMilli (t/instant x)))


(defn ->es
  "`x` as epoch seconds, truncated toward the epoch.

  Sub-second precision is lost, so this is not a round trip for a value
  carrying millis: use `->ems` where that matters."
  [x]
  (.getEpochSecond (t/instant x)))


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
  "An ISO-8601 string as a ZonedDateTime.

  A string carrying only an offset yields a zone of that OFFSET rather than a
  region, so \"2021-07-01T00:00:00-07:00\" comes back at -07:00, not at
  America/Los_Angeles. An offset cannot resolve DST, so pass the result through
  `t/in` with a region where later arithmetic needs one."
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
  "The last whole second of a day, 23:59:59 in `tz`.

  INCLUSIVE, AND A SECOND SHORT. Paired with `start-of-day` it gives a closed
  interval that omits everything after 23:59:59, so a value carrying millis in
  that final second falls in no day at all. Correct only where the data is
  whole seconds.

  Prefer `day-interval`, which is half-open and has neither that gap nor the
  overlap that extending this to the next midnight inclusively would create."
  ([year month day]
   (end-of-day "UTC" year month day))
  ([tz year month day]
   (create-date-time tz year month day 23 59 59)))


(defn start-of-next-day
  "Midnight beginning the day after `year`-`month`-`day`, in `tz`.

  Rolls over a month and a year, and resolves DST the way `start-of-day` does,
  so the span between the two is 23 or 25 hours where the zone changes offset."
  ([year month day]
   (start-of-next-day "UTC" year month day))
  ([tz year month day]
   (let [d (t/date (t/new-date year month day))
         n (.plusDays d 1)]
     (create-date-time tz (t/int (t/year n)) (t/int (t/month n)) (t/day-of-month n) 0 0))))


(defn day-interval
  "One local day as a HALF-OPEN pair, [start end), both ZonedDateTime in `tz`.

  The only day boundary with neither defect. A closed day ending 23:59:59 drops
  anything in that last second; a closed day ending at the next midnight counts
  that midnight in two days. Half-open gives every instant exactly one day,
  which is also what tick's intervals do: consecutive days relate as `:meets`,
  touching without overlapping.

  `end` is the NEXT day's midnight and is excluded, so compare with < rather
  than <=. In PostgreSQL it corresponds to tstzrange(start, end), whose default
  bound specification is already '[)'."
  ([year month day]
   (day-interval "UTC" year month day))
  ([tz year month day]
   [(start-of-day tz year month day)
    (start-of-next-day tz year month day)]))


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


;; Comparison. `=` is the wrong tool for a ZonedDateTime and the reason is not
;; obvious from the type: equality includes the ZONE OBJECT, so two values naming
;; the same instant at the same offset compare false when one carries a
;; ZoneOffset and the other a ZoneRegion. Three constructions in ordinary use
;; produce two different zone classes:
;;
;;   (ZonedDateTime/parse "2019-12-15T17:22Z")   ZoneOffset
;;   (.atZone instant ZoneOffset/UTC)             ZoneOffset
;;   (.atZone instant (ZoneId/of "UTC"))          ZoneRegion
;;
;; and a value read from PostgreSQL arrives normalized to the region. So making
;; every construction site agree is unwinnable: parsing an ISO string is the
;; natural thing to write and it yields the offset form. Compare instants instead.
;;
;; Measured 2026-12-07 across two libraries in one day: a sentinel defined with
;; ZoneOffset/UTC that was `=` to nothing read back from its own column, and a
;; decoder whose restored values were `=` to nothing the database returned, whose
;; round-trip test compared .toInstant and so passed through the defect.

;; A HAZARD same-time? DOES NOT COVER, and the boundary matters because this
;; comment sits next to one it does cover. `java.sql.Timestamp` renders its
;; WALL-CLOCK FIELDS through the legacy hybrid calendar, so a date before the
;; 1582 Gregorian cutover lands on a different day than ISO names:
;;
;;   instant                 iso           Timestamp fields
;;   1900-01-01T00:00:00Z    1900-01-01    1900-01-01      agree
;;   0001-01-01T00:00:00Z    0001-01-01    0001-01-03      two days apart
;;   1582-10-04T00:00:00Z    1582-10-04    1582-09-24      apart
;;
;; `Timestamp/from` and `.toInstant` are EXACT INVERSES, so the instant survives
;; and no test crossing only those two can show this. It bites a reader that
;; rebuilds a ZonedDateTime from the fields rather than from the instant, which
;; then yields a different instant, which same-time? correctly reports as a
;; different time rather than papering over. So this is not fixable by comparing:
;; the fix is to stay past the cutover, or to read from the instant.
;;
;; Found by acn-db and acn-definitions, 2026-12-07, choosing a sentinel for a
;; column that marks "nothing is settled yet". 0001-01-01T00:00:00Z was the
;; obvious choice and read back as 0000-12-30; the sentinel became
;; 1900-01-01T00:00:00Z, which every reader agrees on.

(defn same-time?
  "Whether a and b name the same instant, ignoring zone and offset.

  Use this rather than `=` whenever either side may have been constructed
  elsewhere. Nil-safe: two nils are the same time, one nil is not.

  `=` remains correct where both values are built the same way and is what a map
  key, a set, `distinct` and `group-by` use implicitly, which is the reason to
  construct consistently as well as to compare with this."
  [a b]
  (cond
    (and (nil? a) (nil? b)) true
    (or (nil? a) (nil? b))  false
    :else (= (java.time.Instant/from a) (java.time.Instant/from b))))
