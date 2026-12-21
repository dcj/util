<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# Changelog

Notable changes to [`com.dcj/util-config`](https://clojars.org/com.dcj/util-config). The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.1.0] - 2026-12-20

### Changed

- The coordinate is now `com.dcj/util-config`, published to Clojars. It was `com.dcj.util/config`, published only to a private repository that no consumer could resolve without credentials.
- Depends on `com.dcj/util-edn` 1.1.0, following that library's own rename.
- Clojure 1.12.8, from 1.9.0; environ 1.2.0, from 1.1.0.

### Added

- Tests for the boolean conversion, the not-found path, and `resolve-env-var-values`.
- The JAR carries its Markdown API reference, this changelog, the license, and build provenance naming the commit it was built from.

## Earlier

`com.dcj.util/config` never left `1.0.6-SNAPSHOT`. Every consumer pinned that snapshot and resolved it by timestamp.

[1.1.0]: https://github.com/dcj/util/releases/tag/util-config%2Fv1.1.0
