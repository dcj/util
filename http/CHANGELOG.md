<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# Changelog

Notable changes to [`com.dcj/util-http`](https://clojars.org/com.dcj/util-http). The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.1.0] - 2026-12-20

### Added

- `url-string` accepts a segment that is neither a string nor named. A number in a path was a `ClassCastException` out of `name`, which is how an id arrives in a path. The `stringify` function that does this was present but reader-discarded behind a `#_`, with a `TODO` at its one call site.
- Tests for `url-string`, the status lookups, and the header-date parsing.
- The JAR carries its Markdown API reference, this changelog, the license, and build provenance naming the commit it was built from.

### Removed

- The `slingshot` dependency. `add-parsed-header-times` used `try+` with a plain class catch, which is what `try` already does, and the dependency was never declared: it arrived through clj-http's graph.

### Changed

- The coordinate is now `com.dcj/util-http`, published to Clojars. It was `com.dcj.util/http`, published only to a private repository that no consumer could resolve without credentials.
- clj-http 3.13.1, from 3.12.1. Clojure 1.12.8, from 1.10.3.
- `url-string` tests `sequential?` rather than `vector?` or `list?`, so a lazy seq of segments is accepted.

## Earlier

`com.dcj.util/http` released 1.0.4 and 1.0.5. Every version after those was a snapshot, ending at `1.0.7-SNAPSHOT`, which each consumer resolved by timestamp.

[1.1.0]: https://github.com/dcj/util/releases/tag/util-http%2Fv1.1.0
