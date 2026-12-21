<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# Changelog

Notable changes to [`com.dcj/util-edn`](https://clojars.org/com.dcj/util-edn). The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.1.0] - 2026-12-20

### Changed

- The coordinate is now `com.dcj/util-edn`, published to Clojars. It was `com.dcj.util/edn`, published only to a private repository that no consumer could resolve without credentials.
- Clojure 1.12.8, from 1.9.0.

### Added

- Tests for the file round trip and for `->edn`'s writer and string paths.
- The JAR carries its Markdown API reference, this changelog, the license, and build provenance naming the commit it was built from.

## Earlier

`com.dcj.util/edn` never left `1.0.6-SNAPSHOT`, last touched 2020-11-08. Every consumer pinned that snapshot and resolved it by timestamp.

[1.1.0]: https://github.com/dcj/util/releases/tag/util-edn%2Fv1.1.0
