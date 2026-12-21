<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# com.dcj/util-time

[![Clojars Project](https://img.shields.io/clojars/v/com.dcj/util-time.svg)](https://clojars.org/com.dcj/util-time)
[![md-docs](https://img.shields.io/badge/md--docs-included-green)](https://github.com/dcj/codox-md)
[![build-provenance](https://img.shields.io/badge/build--provenance-included-blue)](https://github.com/dcj/build-provenance)

ZonedDateTime utilities, on [tick](https://github.com/juxt/tick). A zone always comes from an argument, never from the host.

## Install

`deps.edn`:

```clojure
{:deps {com.dcj/util-time {:mvn/version "2.4.0"}}}
```

## util.time.zdt

Construction, conversion and comparison for `java.time.ZonedDateTime`.

```clojure
(require '[util.time.zdt :as zdt])

(zdt/now)                                  ; UTC unless a zone is named
(zdt/now "America/Los_Angeles")

(zdt/create-date-time "UTC" 2026 12 20 17 22)

;; Epoch conversions, both directions, either side of 1970
(zdt/->ems some-zdt)                       ; epoch milliseconds
(zdt/->es  some-zdt)                       ; epoch seconds
(zdt/ems-> 1766251320000 "UTC")
(zdt/es->  1766251320     "UTC")

;; ISO 8601, always 24 characters
(zdt/->iso8601 some-zdt)                   ;=> "2026-12-20T17:22:30.500Z"
(zdt/iso8601-> "2026-12-20T17:22:30.500Z" "UTC")
(zdt/iso8601? s)

(zdt/start-of-day some-zdt)
(zdt/end-of-day some-zdt)
(zdt/start-of-next-day some-zdt)
(zdt/day-interval some-zdt)                ; half-open: [start, next start)
```

`->iso8601` is fixed width on purpose. `Instant/toString` omits trailing zeros, so the same kind of value renders as `2019-12-15T17:22Z` or `2019-12-15T17:22:30.500Z`; variable width breaks fixed-width parsing and makes the strings sort wrongly against each other.

`same-time?` compares the instant. `=` on two `ZonedDateTime` values compares the zone object as well, so the same moment in two zones is not `=`.

## util.time.interval

Intervals that carry their bounds, and Allen's thirteen interval relations.

```clojure
(require '[util.time.interval :as interval])

;; Instant intervals
(interval/closed    start end)             ; [start, end]
(interval/half-open start end)             ; [start, end)

;; Date intervals, for a daterange rather than a tstzrange
(interval/closed-date    (t/date "2026-01-01") (t/date "2026-12-31"))
(interval/half-open-date (t/date "2026-01-01") (t/date "2027-01-01"))

(interval/relation a b)                    ;=> :before, :meets, :overlaps, ...
interval/basic-relations
```

`interval` normalizes its bounds through `t/instant`, so it constructs instant intervals only. A `LocalDate` passed to it raises an `ex-info` pointing at `date-interval`; it used to raise tick's "No implementation of method: :instant of protocol: IConversion", which names the mechanism rather than the mistake.

`resources/sql/interval_relations.sql` carries the same thirteen relations as PostgreSQL range predicates.

## API documentation

The full API reference is embedded in the JAR as Markdown via [codox-md](https://github.com/dcj/codox-md), and is discoverable at runtime through [clj-doc-browse](https://github.com/dcj/clj-doc-browse):

```clojure
(require '[doc.browse :as docs])

(docs/print-doc "util.time.zdt")
(docs/print-doc "util.time.interval")
```

## License

[Eclipse Public License 1.0](../LICENSE) &mdash; Copyright (c) 2026 Clark Communications Corporation
