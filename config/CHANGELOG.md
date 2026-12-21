<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# Changelog

Notable changes to [`com.dcj/util-config`](https://clojars.org/com.dcj/util-config). The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [1.1.1] - 2026-12-21

### Fixed

- `get-env-var`'s docstring now says that it converts four strings to booleans. It said only "environ/env with not-found if env-var not defined", so the embedded API reference, which is what a consumer reads, was silent on the one behavior that surprises: a variable set to `2` arrives as `"2"`, and no variable's name tells a caller which of those two things it will be. Raised by a consumer that reads a pixel-ratio through it and relies on JavaScript to coerce the string.
- `resolve-env-var-values`' docstring now says the boolean conversion does NOT apply there: it looks up through environ directly rather than through `get-env-var`, so `"true"` stays `"true"`.
- `get-edn-file-from-env-var`' docstring now names what an undefined variable raises, `IllegalArgumentException` from `io/reader`, rather than leaving it to be discovered.
- `env-var-defined?`' docstring now says it reports presence rather than truth: an empty string and `"false"` are both defined.
- Two typos in docstrings, "enviornment" and "enviorn/env".

### Added

- Tests pinning the two behaviors above that nothing had asserted: that `resolve-env-var-values` does not convert booleans while `get-env-var` does, and what an undefined variable raises.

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

[1.1.1]: https://github.com/dcj/util/releases/tag/util-config%2Fv1.1.1
[1.1.0]: https://github.com/dcj/util/releases/tag/util-config%2Fv1.1.0
