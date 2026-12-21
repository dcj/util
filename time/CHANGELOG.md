<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# Changelog

Notable changes to [`com.dcj/util-time`](https://clojars.org/com.dcj/util-time). The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [2.4.0] - 2026-12-20

### Changed

- The coordinate is now `com.dcj/util-time`, published to Clojars. It was `com.dcj.util/time`, published to a private repository that replaces an already-published release silently rather than refusing it, so a version number there was never a fixed set of bytes.
- Release tags are now qualified by artifact, `util-time/v2.4.0`. The unqualified `v2.0.0` through `v2.3.0` tags are this library's and are kept.

### Added

- The JAR carries its Markdown API reference, this changelog, the license, and build provenance naming the commit it was built from.

## [2.3.0]

### Added

- `util.time.interval` gains a date path: `date-interval`, `closed-date`, `half-open-date` and the `date?` predicate. `relation` now answers for two date intervals where it threw before.

### Changed

- `interval` given a `LocalDate` raises an `ex-info` pointing at `date-interval`, replacing tick's "No implementation of method: :instant of protocol: IConversion".

`interval` normalizes every bound through `t/instant`, so it was a constructor for instants only: a tstzrange, not a daterange. The private comparison helper did the same, so construction and comparison failed for one reason, and a consumer holding a daterange could decode it to an Interval and then not compare it.

## [2.2.0]

### Added

- `util.time.interval`: intervals that carry their bounds, and Allen's thirteen relations.
- `zdt/same-time?`, because `=` on a `ZonedDateTime` compares the zone object as well as the instant.

## [2.1.0]

### Added

- A half-open day, and epoch conversions that work either side of 1970. `->es` measured an interval from the epoch, which threw for anything before 1970 while `es->` accepted the same negative values, so the round trip was asymmetric.

## [2.0.0]

### Removed

- The `util.time` namespace. Breaking whatever its usage; the consumers that required it pinned 1.0.4 and were last touched between 2012 and 2014.

### Changed

- tick 1.0, from 0.4.23-alpha.

### Added

- `util.time.zdt`, and the `->iso8601` render direction.

Before 2.0.0 this library had never been released: there were no tags, and the artifact every consumer resolved was a JAR built 2022-04-25 that had since diverged from its own source.

[2.4.0]: https://github.com/dcj/util/releases/tag/util-time%2Fv2.4.0
[2.3.0]: https://github.com/dcj/util/releases/tag/v2.3.0
[2.2.0]: https://github.com/dcj/util/releases/tag/v2.2.0
[2.1.0]: https://github.com/dcj/util/releases/tag/v2.1.0
[2.0.0]: https://github.com/dcj/util/releases/tag/v2.0.0
