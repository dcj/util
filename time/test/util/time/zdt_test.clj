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
