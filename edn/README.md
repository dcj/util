<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# com.dcj/util-edn

[![Clojars Project](https://img.shields.io/clojars/v/com.dcj/util-edn.svg)](https://clojars.org/com.dcj/util-edn)
[![md-docs](https://img.shields.io/badge/md--docs-included-green)](https://github.com/dcj/codox-md)
[![build-provenance](https://img.shields.io/badge/build--provenance-included-blue)](https://github.com/dcj/build-provenance)

EDN I/O utilities: read and write pretty-printed EDN files.

## Install

`deps.edn`:

```clojure
{:deps {com.dcj/util-edn {:mvn/version "1.1.0"}}}
```

## Usage

```clojure
(require '[util.edn :as edn])

;; Pretty-printed EDN as a string
(edn/->edn {:a 1 :b [2 3]})

;; Write to a file, read it back
(edn/->file {:a 1 :b [2 3]} "config.edn")
(edn/file-> "config.edn")
;;=> {:a 1, :b [2 3]}
```

`->edn` writes to a writer when given one, and returns a string when given `nil` or nothing. `file->` reads with `clojure.edn/read-string`, so it will not evaluate the data it reads.

## API documentation

The full API reference is embedded in the JAR as Markdown via [codox-md](https://github.com/dcj/codox-md), and is discoverable at runtime through [clj-doc-browse](https://github.com/dcj/clj-doc-browse):

```clojure
(require '[doc.browse :as docs])

(docs/print-doc "util.edn")
```

## License

[Eclipse Public License 1.0](../LICENSE) &mdash; Copyright (c) 2026 Clark Communications Corporation
