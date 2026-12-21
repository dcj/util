<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# com.dcj/util-yaml

[![Clojars Project](https://img.shields.io/clojars/v/com.dcj/util-yaml.svg)](https://clojars.org/com.dcj/util-yaml)
[![md-docs](https://img.shields.io/badge/md--docs-included-green)](https://github.com/dcj/codox-md)
[![build-provenance](https://img.shields.io/badge/build--provenance-included-blue)](https://github.com/dcj/build-provenance)

YAML conversion and I/O utilities, on [clj-yaml](https://github.com/clj-commons/clj-yaml).

## Install

`deps.edn`:

```clojure
{:deps {com.dcj/util-yaml {:mvn/version "1.1.0"}}}
```

## Usage

```clojure
(require '[util.yaml :as yaml])

(yaml/->edn "- name: one\n- name: two\n")
;;=> [{:name "one"} {:name "two"}]

(yaml/file->edn "hosts.yaml")

;; A YAML list of strings, as keywords
(yaml/list-file->edn "roles.yaml")
;;=> [:web :db :cache]

(yaml/->yaml {:a 1 :b [2 3]})
(yaml/->file {:a 1 :b [2 3]} "out.yaml")
```

`->edn` maps over the parsed document, so it expects YAML whose top level is a sequence and returns a vector. Lists nested inside it become vectors rather than the lazy seqs clj-yaml returns, which is what makes the result print and compare as plain data.

`->yaml` writes block style, not flow style.

## API documentation

The full API reference is embedded in the JAR as Markdown via [codox-md](https://github.com/dcj/codox-md), and is discoverable at runtime through [clj-doc-browse](https://github.com/dcj/clj-doc-browse):

```clojure
(require '[doc.browse :as docs])

(docs/print-doc "util.yaml")
```

## License

[Eclipse Public License 1.0](../LICENSE) &mdash; Copyright (c) 2026 Clark Communications Corporation
