<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# Changelog

Notable changes to [`com.dcj/util-json`](https://clojars.org/com.dcj/util-json). The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.1.0] - 2026-12-20

### Changed

- The coordinate is now `com.dcj/util-json`, published to Clojars. It was `com.dcj.util/json`, published only to a private repository that no consumer could resolve without credentials.
- Every dependency now resolves from a public repository. `com.dcj/inet.data` 0.5.9 and `com.dcj/util-time` 2.4.0 are both on Clojars; they were `0.5.9-SNAPSHOT` and `1.5.0-SNAPSHOT` in the same private repository, and `inet.data` needed `com.dcj/hier-set 1.2.1-SNAPSHOT` from there as well. This library could not be built by anyone outside that repository's credentials.
- cheshire 5.13.0, from 5.10.2. Clojure 1.12.8, from 1.11.1.

### Removed

- The direct `tick` dependency. It arrives through `com.dcj/util-time`, which pins 1.0, and naming it twice is how two tick versions land on one classpath and the loser's namespaces vanish.

### Added

- Tests for the round trips and for all five encoders.
- The JAR carries its Markdown API reference, this changelog, the license, and build provenance naming the commit it was built from.

## Earlier

`com.dcj.util/json` never left a snapshot, ending at `1.0.7.3-SNAPSHOT`. Consumers pinned `1.0.7.1-SNAPSHOT` and `1.0.7.2-SNAPSHOT` and resolved them by timestamp.

The `ZonedDateTime` encoder moved from `str` to `util.time.zdt/->iso8601`, and the tick 1.0 migration landed, in versions that were only ever snapshots.

[1.1.0]: https://github.com/dcj/util/releases/tag/util-json%2Fv1.1.0
