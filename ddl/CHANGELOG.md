<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# Changelog

Notable changes to [`com.dcj/util-ddl`](https://clojars.org/com.dcj/util-ddl). The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.1.0] - 2026-12-20

### Fixed

- `create-table` no longer puts a comma after the last column. It gave every column one, so the statement closed on `,\n)` and PostgreSQL rejected it as a syntax error: nothing this function emitted could be executed as it stood. `create-table-column` is unchanged and still takes the separator as an argument, so a caller composing its own statement decides for itself.

### Changed

- The coordinate is now `com.dcj/util-ddl`, published to Clojars. It was `com.dcj.util/ddl`, published only to a private repository that no consumer could resolve without credentials.
- Clojure 1.12.8, from 1.9.0.

### Removed

- The `slingshot` dependency and its `:require`. Neither `throw+` nor `try+` was used anywhere in the namespace.

### Added

- Tests for the column helpers, the data-type lookup, and the printed statement with and without an owner.
- Docstrings now say that these functions print to `*out*` and return `nil`. They said "Returns string of DDL".
- The JAR carries its Markdown API reference, this changelog, the license, and build provenance naming the commit it was built from.

## Earlier

`com.dcj.util/ddl` released 1.0.4 and 1.0.5. Every version after those was `1.0.6-SNAPSHOT`, which its one consumer resolved by timestamp.

[1.1.0]: https://github.com/dcj/util/releases/tag/util-ddl%2Fv1.1.0
