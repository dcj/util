(ns util.time.interval
  "Time intervals that carry their bounds, and Allen's relations over them.

  A tick interval is a map of `:tick/beginning` and `:tick/end`, which carries
  no bound, so tick reads every interval as half-open. That is right for a
  VALIDITY interval, whose end is the beginning of its successor, and wrong for
  an OBSERVED EXTENT, whose endpoints are observations that happened. A
  PostgreSQL `tstzrange` keeps its bound flags in the value and holds `empty`
  and unbounded forms besides, none of which that map can express.

  So the value here holds two instants and two bound flags and can be empty or
  unbounded, and a bare map is not one: a value that is faithful sometimes and
  silently half-open otherwise is what this namespace exists to stop.

  WHICH BOUND IS RIGHT FOLLOWS FROM WHAT THE INTERVAL DESCRIBES, and that
  choice belongs to the caller rather than to a default here. An observed
  extent is closed. A validity interval is half-open."
  (:require [tick.core :as t]
            [tick.protocols :as tick.p]
            [util.time.zdt :as zdt]))


(defprotocol IBounds
  "What tick's ITimeSpan lacks.

  ITimeSpan carries `beginning` and `end` and nothing else, and those two
  methods are exactly why tick's relations can only answer for a half-open
  interval: they have nowhere to read a bound from. This protocol adds the
  bound and the two degenerate cases, and deliberately does NOT redeclare
  beginning and end, because one class cannot carry two protocols with
  same-named methods of the same arity. The endpoints are read with `start` and
  `end` in this namespace, which delegate to that protocol, so the two
  vocabularies agree and a bare tick map still works."
  (beginning-inclusive? [this] "Whether the first instant is a member.")
  (end-inclusive? [this] "Whether the last instant is a member.")
  (empty-interval? [this] "Whether this covers no instant at all.")
  (unbounded? [this] "Whether either end is open-ended."))


(defn start
  "The first instant, or nil when unbounded below.

  A plain function rather than a protocol method, because one class cannot
  carry two protocols with same-named methods and tick's ITimeSpan already
  declares `end`. It reads through that protocol, so anything tick accepts as
  an interval works here, including a bare tick map.

  Named `start` to match the columns these intervals come from, `start_ts` and
  `end_ts`, so the accessor and the column read the same."
  [iv]
  (tick.p/beginning iv))


(defn end
  "The last instant, or nil when unbounded above. See `start`."
  [iv]
  (tick.p/end iv))


(def bound-spellings
  "The four bracket spellings, as PostgreSQL writes them."
  #{"[]" "[)" "(]" "()"})


(defrecord Interval [beginning end beginning-inclusive? end-inclusive? empty?]
  IBounds
  (beginning-inclusive? [_] beginning-inclusive?)
  (end-inclusive? [_] end-inclusive?)
  (empty-interval? [_] (boolean empty?))
  (unbounded? [_] (or (nil? beginning) (nil? end)))

  ;; Implementing tick's protocol gives this type tick's own thirteen
  ;; relations for free. They will answer AS IF it were half-open whatever its
  ;; bounds say, because ITimeSpan gives them no bound to read, so they are
  ;; right for a validity interval and wrong at one instant for an observed
  ;; extent. The relations in this namespace are the ones that honor the bound.
  tick.p/ITimeSpan
  (beginning [_] beginning)
  (end [_] end))


(def empty-interval
  "The interval covering no instant. PostgreSQL's `empty`, which a `[)` range
  whose bounds are equal becomes, discarding both of them."
  (map->Interval {:beginning nil :end nil
                  :beginning-inclusive? false :end-inclusive? false
                  :empty? true}))


(defn interval
  "An interval from `b` to `e` with the bracket spelling `bounds`.

  Instants are normalized so that `=` on two intervals built the same way from
  the same times holds: a ZonedDateTime carries its zone OBJECT into equality,
  so one built with ZoneOffset/UTC is not `=` to one built with the ZoneId, and
  `util.time.zdt/same-time?` exists for the comparison sites that remain.

  A nil bound is unbounded on that side, and its inclusivity is false, since
  there is no instant there to include. Equal instants with an exclusive end
  are `empty-interval`, which is what PostgreSQL stores."
  [b e bounds]
  {:pre [(bound-spellings bounds)]}
  (when (or (instance? java.time.LocalDate b) (instance? java.time.LocalDate e))
    ;; A CLEAR ERROR RATHER THAN TICK'S. Passing a date here threw
    ;; "No implementation of method: :instant of protocol: IConversion found for
    ;; class: java.time.LocalDate", which names the mechanism and not the
    ;; mistake. `date-interval` is the constructor meant.
    (throw (ex-info "interval is for instants; use date-interval for a LocalDate"
                    {:type ::date-passed-to-instant-interval :beginning b :end e})))
  (let [b*     (some-> b t/instant (t/in "UTC"))
        e*     (some-> e t/instant (t/in "UTC"))
        b-inc? (and (some? b*) (= \[ (first bounds)))
        e-inc? (and (some? e*) (= \] (second bounds)))]
    (if (and b* e* (zdt/same-time? b* e*) (not (and b-inc? e-inc?)))
      empty-interval
      (map->Interval {:beginning b* :end e*
                      :beginning-inclusive? b-inc? :end-inclusive? e-inc?
                      :empty? false}))))


(defn closed
  "`[b, e]`, both endpoints members. What an observed extent is."
  [b e]
  (interval b e "[]"))


(defn half-open
  "`[b, e)`, the end excluded. What a validity interval is, and what tick
  assumes of everything."
  [b e]
  (interval b e "[)"))


(defn date?
  "Whether `x` is a `java.time.LocalDate`.

  CHECKED BY CLASS AND NOT BY `(satisfies? tick.p/IConversion x)`, which looks
  like the discriminator and is a trap. That predicate is false for a LocalDate
  and true for an Instant, a ZonedDateTime and an OffsetDateTime, which is the
  split it appears to give. It is ALSO TRUE FOR A LocalDateTime, on which
  `t/instant` silently assumes the JVM's default zone: measured 2026-12-14 under
  America/Los_Angeles, `2024-01-01T00:00` became `2024-01-01T08:00:00Z`. So a
  date path built on that predicate would admit a zoneless value and convert it
  by guessing, which is the hazard a date path exists to remove, except quieter
  because it succeeds rather than throwing."
  [x]
  (instance? java.time.LocalDate x))


(defn date-interval
  "A DATE interval from `b` to `e` with the bracket spelling `bounds`.

  WHAT `interval` CANNOT BUILD. `interval` normalizes every bound through
  `t/instant`, so it is a constructor for instants: a tstzrange, not a
  daterange. A LocalDate has no `IConversion` implementation and throws there,
  and extending that protocol would be worse than the throw, because a date
  would silently become a UTC instant, which is a different quantity from what a
  daterange holds, and midnight-boundary comparisons would then be wrong with
  nothing reporting it.

  SO THE BOUNDS ARE KEPT AS GIVEN. There is nothing to normalize: the
  normalization in `interval` exists because a ZonedDateTime carries its zone
  OBJECT into equality, and a LocalDate has no zone, so `=` and `compare` both
  behave on two of them already.

  BOTH BOUNDS MUST BE DATES, which is the thing a named constructor buys over
  `->Interval`. A mixed interval, a date beginning against an instant end, is
  constructible through the raw record and then compares with a
  ClassCastException rather than a clear error, so it is refused here.

  The empty case is PostgreSQL's: equal bounds with an exclusive end cover no
  day at all, which is what a `[)` daterange whose bounds are equal becomes."
  [b e bounds]
  {:pre [(bound-spellings bounds)]}
  (when-not (and (or (nil? b) (date? b)) (or (nil? e) (date? e)))
    (throw (ex-info "a date interval's bounds must both be java.time.LocalDate"
                    {:type ::not-a-date :beginning b :end e})))
  (let [b-inc? (and (some? b) (= \[ (first bounds)))
        e-inc? (and (some? e) (= \] (second bounds)))]
    (if (and b e (= b e) (not (and b-inc? e-inc?)))
      empty-interval
      (map->Interval {:beginning b :end e
                      :beginning-inclusive? b-inc? :end-inclusive? e-inc?
                      :empty? false}))))


(defn closed-date
  "`[b, e]` over whole days, both endpoints members. What an observed extent
  measured in days is."
  [b e]
  (date-interval b e "[]"))


(defn half-open-date
  "`[b, e)` over whole days, the end excluded. What a validity period is, and
  the only spelling a `daterange` can hold: PostgreSQL canonicalizes all four,
  so every non-empty daterange stores beginning-inclusive and end-exclusive."
  [b e]
  (date-interval b e "[)"))


(defn unbounded-interval
  "An interval open at either or both ends. A nil `b` or `e` is open there."
  ([] (interval nil nil "()"))
  ([b e] (interval b e "[]")))


(defn ->tick
  "This interval as a tick map, which LOSES its bounds and cannot carry empty
  or unbounded. For handing to a tick function that wants a map; never for
  storing or comparing."
  [iv]
  {:tick/beginning (start iv) :tick/end (end iv)})


;; ---------------------------------------------------------------------------
;; Allen's relations, honoring the bounds.
;;
;; A boundary is a pair of an instant and an inclusivity, and comparing two
;; boundaries needs both. At the same instant a lower bound that INCLUDES it
;; starts earlier than one that excludes it, and an upper bound that EXCLUDES
;; it ends earlier than one that includes it. That is PostgreSQL's own
;; ordering, and the three outcomes of comparing one interval's upper boundary
;; to another's lower are what divide a gap from a touch from an overlap.
;;
;; Verified against PostgreSQL: two spans meeting at an instant SHARE it when
;; both bounds include it, are adjacent when exactly one does, and are
;; strictly-left with the instant in neither when neither does. That last case
;; is `:precedes`, and Allen's thirteen have no separate name for it.

(defn- boundary-key
  "A comparable key for one boundary's endpoint.

  A DATE PASSES THROUGH. `compare` on two LocalDates already answers, measured
  as -5 between 2010-01-01 and 2015-01-01 and 0 against itself, so converting
  one to an instant buys nothing and costs the quantity: `t/instant` has no
  implementation for a LocalDate, which is why `relation` threw on two date
  intervals before this. Everything else normalizes as it always did.

  The boundary logic below is unchanged and correct for either, because it
  compares keys and inclusivity flags rather than instants as such."
  [x]
  (if (date? x) x (t/instant x)))

(defn- lower-cmp
  "Compare two intervals' lower boundaries. At the same instant, inclusive
  first, since it starts earlier."
  [a b]
  (let [c (compare (boundary-key (start a)) (boundary-key (start b)))]
    (if (zero? c)
      (compare (if (beginning-inclusive? a) 0 1) (if (beginning-inclusive? b) 0 1))
      c)))

(defn- upper-cmp
  "Compare two intervals' upper boundaries. At the same instant, exclusive
  first, since it ends earlier."
  [a b]
  (let [c (compare (boundary-key (end a)) (boundary-key (end b)))]
    (if (zero? c)
      (compare (if (end-inclusive? a) 1 0) (if (end-inclusive? b) 1 0))
      c)))

(defn- upper-vs-lower
  "How `a`'s upper boundary stands to `b`'s lower one: `:gap` when nothing of
  `a` reaches `b` and an instant lies between or neither claims the shared
  one, `:touch` when they abut with no instant shared and none left out, and
  `:overlap` when they share at least one instant."
  [a b]
  (let [c (compare (boundary-key (end a)) (boundary-key (start b)))]
    (cond
      (neg? c) :gap
      (pos? c) :overlap
      :else    (let [ai (end-inclusive? a) bi (beginning-inclusive? b)]
                 (cond
                   (and ai bi)       :overlap
                   (or ai bi)        :touch
                   :else             :gap)))))

(defn relation
  "Which of Allen's thirteen relations `a` bears to `b`, as a keyword.

  `:undefined-empty` when either is empty and `:undefined-unbounded` when
  either is open-ended, because the algebra is defined over two intervals with
  four comparable endpoints and neither case has them.

  The bounds are honored, which is the whole reason this exists rather than
  tick's relations: two spans meeting at an instant are `:overlaps` when both
  bounds include it and `:meets` when exactly one does, and tick answers
  `:meets` for both because its protocol gives it no bound to read."
  [a b]
  (cond
    (or (empty-interval? a) (empty-interval? b))       :undefined-empty
    (or (unbounded? a) (unbounded? b))                 :undefined-unbounded
    :else
    (let [ls (lower-cmp a b)
          us (upper-cmp a b)]
      (case [(upper-vs-lower a b) (upper-vs-lower b a)]
        [:gap :overlap] :precedes
        [:gap :touch]   :precedes
        [:gap :gap]     :precedes
        [:touch :overlap] :meets
        [:touch :gap]     :meets
        [:overlap :gap]   :preceded-by
        [:touch :touch]   :meets
        [:overlap :touch] :met-by
        [:overlap :overlap]
        (cond
          (and (zero? ls) (zero? us)) :equals
          (zero? ls)                  (if (neg? us) :starts :started-by)
          (zero? us)                  (if (pos? ls) :finishes :finished-by)
          (and (pos? ls) (neg? us))   :during
          (and (neg? ls) (pos? us))   :contains
          (and (neg? ls) (neg? us))   :overlaps
          :else                       :overlapped-by)))))

(def basic-relations
  "Allen's thirteen, as `relation` names them."
  #{:precedes :preceded-by :meets :met-by :overlaps :overlapped-by
    :starts :started-by :during :contains :finishes :finished-by :equals})
