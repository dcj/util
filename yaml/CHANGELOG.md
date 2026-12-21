<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# Changelog

Notable changes to [`com.dcj/util-yaml`](https://clojars.org/com.dcj/util-yaml). The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.1.0] - 2026-12-20

### Fixed

- `clojure.walk` is required explicitly. `vectorize-list-values` calls `walk/postwalk`, and the namespace reached it only because clj-yaml happens to load it, so a change there would have broken this library.

### Changed

- The coordinate is now `com.dcj/util-yaml`, published to Clojars. It was `com.dcj.util/yaml`, published only to a private repository that no consumer could resolve without credentials.
- clj-yaml 1.0.30, from 0.7.2. Clojure 1.12.8, from 1.10.1.

### Added

- Tests for the round trip, the nested-list vectorization, and `list-file->edn`.
- The JAR carries its Markdown API reference, this changelog, the license, and build provenance naming the commit it was built from.

## Earlier

`com.dcj.util/yaml` never left a snapshot: `1.0.6-SNAPSHOT`, then `1.0.6.1-SNAPSHOT`, then `1.0.6.2-SNAPSHOT`. Every consumer pinned the last of those and resolved it by timestamp.

[1.1.0]: https://github.com/dcj/util/releases/tag/util-yaml%2Fv1.1.0
