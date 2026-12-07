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
