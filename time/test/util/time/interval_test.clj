(ns util.time.interval-test
  (:require [clojure.test :refer [deftest is testing]]
            [tick.core :as t]
            [tick.alpha.interval :as ti]
            [util.time.interval :as iv]))

(defn- T [m] (format "2026-01-01T%02d:00:00Z" m))

(deftest start-and-end-read-through-ticks-protocol
  ;; They are plain functions rather than protocol methods, because one class
  ;; cannot carry two protocols with same-named methods and tick's ITimeSpan
  ;; already declares `end`. Reading through that protocol is what lets them
  ;; work on a bare tick map as well as on this type.
  (let [a (iv/closed (T 0) (T 1))]
    (is (= (t/instant (T 0)) (t/instant (iv/start a))))
    (is (= (t/instant (T 1)) (t/instant (iv/end a))))
    (testing "and on a tick map, which carries no bound"
      (let [m {:tick/beginning (t/instant (T 2)) :tick/end (t/instant (T 3))}]
        (is (= (t/instant (T 2)) (t/instant (iv/start m))))))))

(deftest bounds-are-carried-and-the-degenerate-cases-are-distinct
  (is (true?  (iv/end-inclusive? (iv/closed (T 0) (T 1)))))
  (is (false? (iv/end-inclusive? (iv/half-open (T 0) (T 1)))))
  (testing "equal instants: a point when the end is included, empty when not,
            which is what PostgreSQL stores either way"
    (is (not (iv/empty-interval? (iv/closed (T 1) (T 1)))))
    (is (iv/empty-interval? (iv/half-open (T 1) (T 1)))))
  (testing "an unbounded end is nil and is not inclusive, there being no
            instant there to include"
    (let [u (iv/interval (T 0) nil "[]")]
      (is (iv/unbounded? u))
      (is (nil? (iv/end u)))
      (is (false? (iv/end-inclusive? u)))))
  (testing "= holds across identical construction, because instants are
            normalized: a ZonedDateTime carries its zone OBJECT into equality"
    (is (= (iv/closed (T 0) (T 1)) (iv/closed (T 0) (T 1))))
    (is (not= (iv/closed (T 0) (T 1)) (iv/half-open (T 0) (T 1)))
        "and the bound is part of the value")))

(deftest the-boundary-is-where-the-bounds-decide-the-relation
  ;; Each verified against PostgreSQL: two spans meeting at an instant share it
  ;; when both bounds include it, abut when exactly one does, and are strictly
  ;; left with the instant in neither when neither does.
  (is (= :overlaps (iv/relation (iv/closed (T 0) (T 1)) (iv/closed (T 1) (T 2))))
      "both include the shared instant")
  (is (= :meets (iv/relation (iv/half-open (T 0) (T 1)) (iv/closed (T 1) (T 2))))
      "exactly one includes it")
  (is (= :meets (iv/relation (iv/closed (T 0) (T 1)) (iv/interval (T 1) (T 2) "(]")))
      "exactly one includes it, the other way round")
  (is (= :precedes (iv/relation (iv/half-open (T 0) (T 1)) (iv/interval (T 1) (T 2) "(]")))
      "neither includes it, so the instant is in neither and there is a gap")
  (testing "which is the difference from tick, whose protocol gives it no bound"
    (is (= :meets (ti/relation (iv/closed (T 0) (T 1)) (iv/closed (T 1) (T 2))))
        "tick answers :meets where the bounds say :overlaps")))

(deftest every-one-of-allens-thirteen-is-reachable
  (let [b (iv/closed (T 4) (T 8))
        cases {:precedes      (iv/closed (T 0) (T 2))
               :meets         (iv/half-open (T 0) (T 4))
               :overlaps      (iv/half-open (T 2) (T 6))
               :starts        (iv/closed (T 4) (T 6))
               :during        (iv/closed (T 5) (T 7))
               :finishes      (iv/closed (T 6) (T 8))
               :equals        (iv/closed (T 4) (T 8))
               :finished-by   (iv/closed (T 2) (T 8))
               :contains      (iv/closed (T 2) (T 10))
               :started-by    (iv/closed (T 4) (T 10))
               :overlapped-by (iv/interval (T 6) (T 10) "(]")
               :met-by        (iv/interval (T 8) (T 10) "(]")
               :preceded-by   (iv/closed (T 10) (T 12))}]
    (doseq [[expected a] cases]
      (is (= expected (iv/relation a b)) (name expected)))
    (is (= iv/basic-relations (set (keys cases)))
        "and the cases cover the thirteen, compared against the set itself
         rather than against a count")))

(deftest inclusivity-breaks-a-tie-at-an-equal-instant
  ;; Found by mutation: reversing the upper tie-break broke nothing, because the
  ;; exhaustive test below asserts TOTALITY and COVERAGE rather than
  ;; correctness, and the reversal only swaps `starts` with `started-by`, both
  ;; of which stay in the set and stay reachable. These two cases are what pin
  ;; the ordering, and both were verified against PostgreSQL.
  (testing "at the same upper instant, the EXCLUSIVE end comes first"
    (is (= :starts (iv/relation (iv/interval (T 0) (T 4) "[)")
                                (iv/interval (T 0) (T 4) "[]"))))
    (is (= :started-by (iv/relation (iv/interval (T 0) (T 4) "[]")
                                    (iv/interval (T 0) (T 4) "[)")))))
  (testing "at the same lower instant, the INCLUSIVE start comes first"
    (is (= :finishes (iv/relation (iv/interval (T 0) (T 4) "(]")
                                  (iv/interval (T 0) (T 4) "[]"))))
    (is (= :finished-by (iv/relation (iv/interval (T 0) (T 4) "[]")
                                     (iv/interval (T 0) (T 4) "(]"))))))

(deftest the-classification-is-total-over-every-bound-spelling
  ;; Exhaustive rather than sampled: a hand-picked fixture has missed a case
  ;; three times in this family's history.
  (let [ivs (for [a (range 5) b (range 5) :when (< a b)
                  s ["[]" "[)" "(]" "()"]]
              (iv/interval (T a) (T b) s))
        pairs (for [x ivs y ivs] [x y])
        rels  (map (fn [[x y]] (iv/relation x y)) pairs)]
    (is (seq pairs) "the grid is not empty, so a pass means something")
    (is (every? iv/basic-relations rels)
        "every pair lands on one of the thirteen, with no fallthrough")
    (is (= iv/basic-relations (set rels))
        "and the grid reaches all of them")))

(deftest empty-and-unbounded-have-no-relation
  (let [a (iv/closed (T 0) (T 1))]
    (is (= :undefined-empty (iv/relation iv/empty-interval a)))
    (is (= :undefined-empty (iv/relation a iv/empty-interval)))
    (is (= :undefined-unbounded (iv/relation (iv/unbounded-interval) a)))
    (is (= :undefined-unbounded (iv/relation a (iv/interval (T 0) nil "[)"))))))

(deftest a-tick-map-is-lossy-and-->tick-says-so
  (let [closed (iv/closed (T 0) (T 1))
        m      (iv/->tick closed)]
    (is (= #{:tick/beginning :tick/end} (set (keys m))))
    (is (= :meets (ti/relation m {:tick/beginning (t/instant (T 1))
                                  :tick/end (t/instant (T 2))}))
        "the map has lost the bound, so tick reads it half-open: this is why a
         bare map is not accepted as an interval")))

;; ---------------------------------------------------------------------------
;; Date intervals. `interval` normalizes every bound through `t/instant`, so it
;; is a constructor for instants; these cover the daterange case it cannot hold.

(def ^:private d #(java.time.LocalDate/parse %))

(deftest date-interval-keeps-its-bounds-test
  (testing "the bounds are kept as given, with nothing normalized: a LocalDate
            has no zone, so there is no equality hazard to normalize away"
    (let [iv (iv/half-open-date (d "2010-12-29") (d "2026-12-08"))]
      (is (= (d "2010-12-29") (iv/start iv)))
      (is (= (d "2026-12-08") (iv/end iv)))
      (is (true? (iv/beginning-inclusive? iv)))
      (is (false? (iv/end-inclusive? iv)))))
  (testing "an open upper bound, which is how a current validity period is held"
    (let [iv (iv/half-open-date (d "2026-12-08") nil)]
      (is (nil? (iv/end iv)))
      (is (true? (iv/unbounded? iv)))))
  (testing "closed, for an extent measured in whole days"
    (is (true? (iv/end-inclusive? (iv/closed-date (d "2024-01-25") (d "2024-02-21"))))))
  (testing "all four spellings"
    (is (= [true false] ((juxt iv/beginning-inclusive? iv/end-inclusive?)
                         (iv/date-interval (d "2024-01-01") (d "2024-02-01") "[)"))))
    (is (= [false true] ((juxt iv/beginning-inclusive? iv/end-inclusive?)
                         (iv/date-interval (d "2024-01-01") (d "2024-02-01") "(]"))))))

(deftest date-interval-empty-and-refusals-test
  (testing "EQUAL BOUNDS WITH AN EXCLUSIVE END ARE EMPTY, which is what a [)
            daterange whose bounds are equal becomes in PostgreSQL"
    (is (true? (iv/empty-interval? (iv/half-open-date (d "2024-01-01") (d "2024-01-01")))))
    (is (false? (iv/empty-interval? (iv/closed-date (d "2024-01-01") (d "2024-01-01"))))))
  (testing "BOTH BOUNDS MUST BE DATES. A mixed interval is constructible through
            the raw record and then compares with a ClassCastException rather
            than a clear error, so the named constructor refuses it."
    (is (thrown? clojure.lang.ExceptionInfo
                 (iv/half-open-date (d "2024-01-01")
                                          (java.time.ZonedDateTime/parse "2024-02-01T00:00Z"))))
    (is (thrown? clojure.lang.ExceptionInfo
                 (iv/half-open-date (java.time.Instant/parse "2024-01-01T00:00:00Z") nil))))
  (testing "and `interval` names the mistake rather than tick's mechanism"
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"use date-interval"
                          (iv/half-open (d "2024-01-01") (d "2024-02-01"))))))

(deftest relation-works-on-date-intervals-test
  (testing "RELATION IS THE WHOLE POINT OF THE TYPE and threw on two date
            intervals before this, from the same normalization that blocked
            construction. `compare` on two LocalDates already answers."
    (let [a (iv/half-open-date (d "2010-01-01") (d "2012-01-01"))
          b (iv/half-open-date (d "2011-01-01") (d "2013-01-01"))]
      (is (= :overlaps (iv/relation a b)))))
  (testing "the bound is honored at a shared boundary, as for instants: two
            half-open periods abutting on one day touch rather than overlap,
            which is what makes abutting validity periods non-overlapping"
    (let [a (iv/half-open-date (d "2010-01-01") (d "2012-01-01"))
          b (iv/half-open-date (d "2012-01-01") (d "2013-01-01"))]
      (is (= :meets (iv/relation a b)))))
  (testing "and a closed period sharing its last day with the next one's first
            overlaps rather than meets"
    (let [a (iv/closed-date (d "2010-01-01") (d "2012-01-01"))
          b (iv/closed-date (d "2012-01-01") (d "2013-01-01"))]
      (is (= :overlaps (iv/relation a b))))))

(deftest date-relations-agree-with-instant-relations-test
  (testing "THE DATE PATH ANSWERS WHAT THE INSTANT PATH ANSWERS on structurally
            identical inputs, which is the check that matters: the instant path
            is the established-correct one, verified against PostgreSQL, so
            agreement on every Allen case in both bound spellings is what says
            the date path is right rather than merely working."
    (let [d #(java.time.LocalDate/parse %)
          z #(java.time.ZonedDateTime/parse (str % "T00:00Z"))
          cases [["2010-01-01" "2011-01-01" "2012-01-01" "2013-01-01"]  ; gap
                 ["2010-01-01" "2012-01-01" "2012-01-01" "2013-01-01"]  ; abutting
                 ["2010-01-01" "2012-01-01" "2011-01-01" "2013-01-01"]  ; overlapping
                 ["2010-01-01" "2014-01-01" "2011-01-01" "2012-01-01"]  ; contained
                 ["2010-01-01" "2012-01-01" "2010-01-01" "2012-01-01"]  ; equal
                 ["2010-01-01" "2012-01-01" "2010-01-01" "2013-01-01"]  ; shared start
                 ["2010-01-01" "2013-01-01" "2011-01-01" "2013-01-01"]] ; shared end
          ]
      (doseq [[a1 a2 b1 b2] cases]
        (is (= (iv/relation (iv/half-open (z a1) (z a2)) (iv/half-open (z b1) (z b2)))
               (iv/relation (iv/half-open-date (d a1) (d a2)) (iv/half-open-date (d b1) (d b2))))
            (str "half-open " a1 "/" a2 " vs " b1 "/" b2))
        (is (= (iv/relation (iv/closed (z a1) (z a2)) (iv/closed (z b1) (z b2)))
               (iv/relation (iv/closed-date (d a1) (d a2)) (iv/closed-date (d b1) (d b2))))
            (str "closed " a1 "/" a2 " vs " b1 "/" b2))))))
