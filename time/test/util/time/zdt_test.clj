(ns util.time.zdt-test
  "The invariants this library exists to provide.

  There were no tests before. These are written as properties rather than as
  expected literals wherever a literal would merely restate the implementation:
  the useful assertions here are that a round trip returns what went in, that
  every instant belongs to exactly one day, and that no function reads the
  JVM default zone."
  (:require [clojure.test :refer [deftest is testing]]
            [util.time.zdt :as zdt]))

(def ^:private la "America/Los_Angeles")

;;; ---------------------------------------------------------------------------
;;; Zone comes from an argument, never from the host

(deftest now-is-utc-and-ignores-the-host-zone
  (testing "no-argument now is UTC regardless of the JVM default"
    ;; The point of the library: a caller gets a zone it chose, so the value is
    ;; the same whatever the host is set to. Done by changing the default around
    ;; the call rather than by asserting the default, since CI and a laptop
    ;; differ and the test must mean the same thing on both.
    (let [original (java.util.TimeZone/getDefault)]
      (try
        (doseq [host ["America/Los_Angeles" "UTC" "Australia/Sydney"]]
          (java.util.TimeZone/setDefault (java.util.TimeZone/getTimeZone host))
          (is (= "UTC" (str (.getZone (zdt/now))))
              (str "now should be UTC with the host at " host))
          (is (= la (str (.getZone (zdt/now la))))
              (str "now with a zone should honor it with the host at " host)))
        (finally (java.util.TimeZone/setDefault original)))))

  (testing "start-of-day and day-interval do not read the host zone either"
    (let [original (java.util.TimeZone/getDefault)]
      (try
        (let [under (fn [host]
                      (java.util.TimeZone/setDefault (java.util.TimeZone/getTimeZone host))
                      [(zdt/->ems (zdt/start-of-day la 2021 7 1))
                       (mapv zdt/->ems (zdt/day-interval la 2021 7 1))])]
          (is (= (under "UTC") (under "Australia/Sydney") (under "America/New_York"))
              "the same local day must denote the same instants on any host"))
        (finally (java.util.TimeZone/setDefault original))))))

;;; ---------------------------------------------------------------------------
;;; Epoch conversions

(deftest epoch-round-trips
  (testing "ems survives a round trip exactly"
    (doseq [ms [0 1 1625122800000 1625122800999 -315619200000]]
      (is (= ms (zdt/->ems (zdt/ems-> ms))) (str "ms " ms))))

  (testing "es survives a round trip exactly"
    (doseq [s [0 1 1625122800 -315619200]]
      (is (= s (zdt/->es (zdt/es-> s))) (str "s " s))))

  (testing "es truncates toward the epoch rather than rounding"
    (is (= 1625122800 (zdt/->es (zdt/ems-> 1625122800999))))
    (is (= 1625122800999 (zdt/->ems (zdt/ems-> 1625122800999)))
        "ems keeps what es drops")))

(deftest every-pair-round-trips-in-both-directions
  "Each encode/decode pair, entered from either side.

  Suggested by the acn-definitions session, whose point was that a function able
  to produce what it cannot consume is the same shape as a decoder populated
  beside an empty encoder: testing one direction of a pair can pass while the
  pair is broken. ->es and ->ems were exactly that, accepting only instants
  after 1970 while es-> accepted any.

  Instants are compared rather than values, because a round trip is only
  required to preserve the moment: ->iso8601 renders UTC and iso8601-> returns
  the offset it finds, so the zone legitimately differs across one."
  (let [instant-of #(.toInstant %)]

    (testing "ems: scalar in, and ZonedDateTime in"
      (doseq [ms [0 1 1625122800000 1625122800999 -315619200000]]
        (is (= ms (-> ms zdt/ems-> zdt/->ems)) (str "from " ms)))
      (doseq [z [(zdt/ems-> 1625122800999) (zdt/ems-> la 1625122800999)
                 (zdt/create-date-time "UTC" 1960 1 1 0 0)]]
        (is (= (instant-of z) (-> z zdt/->ems zdt/ems-> instant-of))
            (str "from " (pr-str z)))))

    (testing "es: scalar in, and ZonedDateTime in"
      (doseq [s [0 1 1625122800 -315619200]]
        (is (= s (-> s zdt/es-> zdt/->es)) (str "from " s)))
      ;; Whole seconds only, since ->es truncates. A sub-second value round
      ;; trips to the second, which is the documented loss rather than a defect.
      (doseq [z [(zdt/ems-> 1625122800000) (zdt/create-date-time la 2021 7 1 13 45 30)]]
        (is (= (instant-of z) (-> z zdt/->es zdt/es-> instant-of))
            (str "from " (pr-str z))))
      (is (not= (instant-of (zdt/ems-> 1625122800999))
                (-> (zdt/ems-> 1625122800999) zdt/->es zdt/es-> instant-of))
          "a sub-second value does NOT survive es, and the test says so rather than avoiding it"))

    (testing "iso8601: string in, and ZonedDateTime in"
      ;; The pair definitions depends on, and the one direction neither of us
      ;; had covered.
      (doseq [str-in ["2021-07-01T07:00:00.999Z" "1970-01-01T00:00:00.000Z"]]
        (is (= str-in (-> str-in zdt/iso8601-> zdt/->iso8601)) (str "from " str-in)))
      (doseq [z [(zdt/ems-> 1625122800999) (zdt/ems-> la 1625122800999)
                 (zdt/now) (zdt/now la)]]
        (is (= (.toEpochMilli (instant-of z))
               (.toEpochMilli (-> z zdt/->iso8601 zdt/iso8601-> instant-of)))
            (str "from " (pr-str z))))
      (is (zdt/iso8601? (zdt/->iso8601 (zdt/iso8601-> "2021-07-01T00:00:00-07:00")))
          "a string carrying an offset renders as a recognized UTC instant"))))


(deftest epoch-conversions-work-before-1970
  (testing "a pre-epoch instant converts rather than throwing"
    ;; Regression. These were computed as an interval measured from the epoch,
    ;; which must run forwards, so any earlier instant raised "Interval must
    ;; span between two times, the first must be before the second" while es->
    ;; accepted the same negative values.
    (let [z (zdt/create-date-time "UTC" 1960 1 1 0 0)]
      (is (= -315619200 (zdt/->es z)))
      (is (= -315619200000 (zdt/->ems z)))
      (is (= (zdt/->ems z) (zdt/->ems (zdt/ems-> (zdt/->ems z))))))))

;;; ---------------------------------------------------------------------------
;;; The day boundary

(deftest day-interval-is-half-open
  (testing "a day begins at its own midnight and ends at the next"
    (let [[s e] (zdt/day-interval la 2021 7 1)]
      (is (= (zdt/->ems (zdt/start-of-day la 2021 7 1)) (zdt/->ems s)))
      (is (= (zdt/->ems (zdt/start-of-day la 2021 7 2)) (zdt/->ems e)))))

  (testing "every instant falls in exactly one day, with no gap and no overlap"
    ;; This is the whole reason the function exists. The instants chosen are the
    ;; ones the other two forms get wrong: the final millisecond of a day, which
    ;; a 23:59:59 end excludes from both days, and midnight itself, which a
    ;; next-midnight-INCLUSIVE end counts in two.
    (let [days   (map #(zdt/day-interval la 2021 6 %) [29 30])
          days   (concat days [(zdt/day-interval la 2021 7 1)])
          within (fn [ms [s e]] (and (>= ms (zdt/->ems s)) (< ms (zdt/->ems e))))
          probes [(dec (zdt/->ems (zdt/start-of-day la 2021 6 30)))   ; 23:59:59.999 of Jun 29
                  (zdt/->ems (zdt/start-of-day la 2021 6 30))          ; midnight itself
                  (dec (zdt/->ems (zdt/start-of-day la 2021 7 1)))     ; last ms of Jun 30
                  (zdt/->ems (zdt/start-of-day la 2021 7 1))]]
      (doseq [ms probes]
        (is (= 1 (count (filter #(within ms %) days)))
            (str ms " should fall in exactly one of the three days")))))

  (testing "end-of-day is the closed form, and is a second short"
    ;; Kept as it is because nine call sites pair it with start-of-day. The
    ;; assertion records what they have rather than endorsing it.
    (let [eod (zdt/end-of-day la 2021 7 1)
          nxt (zdt/start-of-next-day la 2021 7 1)]
      (is (= 1000 (- (zdt/->ems nxt) (zdt/->ems eod)))
          "a full second lies after end-of-day and before the next day"))))

(deftest start-of-next-day-rolls-over-and-respects-dst
  (testing "month and year boundaries"
    (is (= (zdt/->ems (zdt/start-of-day la 2021 8 1))
           (zdt/->ems (zdt/start-of-next-day la 2021 7 31))))
    (is (= (zdt/->ems (zdt/start-of-day la 2022 1 1))
           (zdt/->ems (zdt/start-of-next-day la 2021 12 31)))))

  (testing "a day is 23 or 25 hours where the zone changes offset"
    (let [hours (fn [y m d]
                  (let [[s e] (zdt/day-interval la y m d)]
                    (/ (- (zdt/->es e) (zdt/->es s)) 3600.0)))]
      (is (= 24.0 (hours 2021 7 1)))
      (is (= 23.0 (hours 2021 3 14)) "spring forward")
      (is (= 25.0 (hours 2021 11 7)) "fall back"))))

;;; ---------------------------------------------------------------------------
;;; The string form

(deftest iso8601-renders-a-stable-key
  (testing "fixed width, UTC, no zone suffix"
    (let [s (zdt/->iso8601 (zdt/ems-> 1625122800999))]
      (is (= "2021-07-01T07:00:00.999Z" s))
      (is (= 24 (count s)))
      (is (zdt/iso8601? s) "what it renders must be what it recognizes")))

  (testing "the same instant renders identically from any representation"
    (let [ms 1625122800999
          z  (zdt/ems-> ms)]
      (is (= (zdt/->iso8601 z)
             (zdt/->iso8601 (zdt/ems-> la ms))
             (zdt/->iso8601 (.toInstant z)))
          "zone of the argument must not change the rendered instant")))

  (testing "nil in, nil out"
    (is (nil? (zdt/->iso8601 nil))))

  (testing "iso8601? rejects what ->iso8601 would not produce"
    (is (not (zdt/iso8601? "2021-07-01T07:00:00Z")) "no millis")
    (is (not (zdt/iso8601? "2021-07-01T07:00:00.999Z[UTC]")) "zone suffix")
    (is (not (zdt/iso8601? "us.fdps.2021-06-06T12:01:38Z.000/11/100")) "embedded")
    (is (not (zdt/iso8601? nil)))))

(deftest iso8601-parse-keeps-an-offset-not-a-region
  (testing "a string with only an offset yields that offset as its zone"
    ;; Worth pinning: the result is a ZonedDateTime, so it looks region-zoned,
    ;; but an offset cannot resolve DST.
    (let [z (zdt/iso8601-> "2021-07-01T00:00:00-07:00")]
      (is (zdt/is-a? z))
      (is (= "-07:00" (str (.getZone z)))))))

(deftest is-a?-identifies-a-zoned-date-time
  (is (zdt/is-a? (zdt/now)))
  (is (not (zdt/is-a? (.toInstant (zdt/now)))))
  (is (not (zdt/is-a? "2021-07-01T00:00:00Z")))
  (is (not (zdt/is-a? nil))))


(deftest same-time?-ignores-the-zone-object
  (testing "the offset and region forms of one instant are same-time? but not ="
    ;; ZonedDateTime equality includes the zone OBJECT, so these compare false
    ;; under = while naming the same instant at the same offset. A value read
    ;; from PostgreSQL arrives as the region form; ZonedDateTime/parse of an ISO
    ;; string yields the offset form.
    (let [offset-form (java.time.ZonedDateTime/parse "2019-12-15T17:22Z")
          region-form (.atZone (java.time.Instant/parse "2019-12-15T17:22:00Z")
                               (java.time.ZoneId/of "UTC"))]
      (is (not= offset-form region-form)
          "if this ever passes, = became safe and this function is redundant")
      (is (zdt/same-time? offset-form region-form))))

  (testing "a real difference is still a difference"
    (is (not (zdt/same-time? (java.time.ZonedDateTime/parse "2019-12-15T17:22Z")
                             (java.time.ZonedDateTime/parse "2019-12-15T17:23Z")))))

  (testing "the same instant expressed in another zone"
    (is (zdt/same-time? (java.time.ZonedDateTime/parse "2019-12-15T17:22Z")
                        (java.time.ZonedDateTime/parse "2019-12-15T12:22-05:00"))))

  (testing "nil-safe: two nils match, one nil does not"
    (is (zdt/same-time? nil nil))
    (is (not (zdt/same-time? nil (zdt/now))))
    (is (not (zdt/same-time? (zdt/now) nil))))

  (testing "it accepts an Instant on either side, since callers hold both"
    (let [i (java.time.Instant/parse "2019-12-15T17:22:00Z")]
      (is (zdt/same-time? i (.atZone i (java.time.ZoneId/of "UTC")))))))


(deftest ^:utc-jvm timestamp-fields-use-the-legacy-calendar
  (testing "a pre-1582 instant renders a different DAY through Timestamp's fields"
    ;; Not something same-time? can fix: the instant survives Timestamp/from and
    ;; .toInstant exactly, so this bites a reader that rebuilds a date from the
    ;; FIELDS. Tagged :utc-jvm because under a distant default zone the field
    ;; rendering shifts the day as well and the calendar effect is confounded.
    (doseq [[iso expect-shift] [["1900-01-01T00:00:00Z" false]
                                ["1583-01-01T00:00:00Z" false]
                                ["0001-01-01T00:00:00Z" true]
                                ["1582-10-04T00:00:00Z" true]]]
      (let [inst (java.time.Instant/parse iso)
            iso-day (subs (str (.atZone inst (java.time.ZoneId/of "UTC"))) 0 10)
            ts-day  (subs (str (java.sql.Timestamp/from inst)) 0 10)]
        (is (= expect-shift (not= iso-day ts-day))
            (str iso " iso=" iso-day " timestamp=" ts-day))
        (is (= inst (.toInstant (java.sql.Timestamp/from inst)))
            (str iso ": the INSTANT round-trips exactly either way, which is why"
                 " a test crossing only Timestamp/from and .toInstant cannot"
                 " detect this"))))))
