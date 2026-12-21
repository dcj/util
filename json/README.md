<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# com.dcj/util-json

[![Clojars Project](https://img.shields.io/clojars/v/com.dcj/util-json.svg)](https://clojars.org/com.dcj/util-json)
[![md-docs](https://img.shields.io/badge/md--docs-included-green)](https://github.com/dcj/codox-md)
[![build-provenance](https://img.shields.io/badge/build--provenance-included-blue)](https://github.com/dcj/build-provenance)

JSON conversion and I/O utilities on [cheshire](https://github.com/dakrone/cheshire), with encoders for `java.time` and [inet.data](https://github.com/dcj/inet.data) types.

## Install

`deps.edn`:

```clojure
{:deps {com.dcj/util-json {:mvn/version "1.1.0"}}}
```

## Usage

```clojure
(require '[util.json :as json])

(json/->edn "{\"a\":1}")                ;=> {:a 1}
(json/->edn "{\"a\":1}" false)          ;=> {"a" 1}
(json/file->edn "data.json")

(json/->json {:a 1 :b [2 3]})           ; pretty-printed
(json/->json false {:a 1 :b [2 3]})     ; not

(json/->file {:a 1} "out.json")
(json/->file {:a 1} "out.json" false)
```

`->json` takes `pretty?` as its **first** argument and `->file` takes it as its **third**. The two read in opposite orders; both are kept as they are, because changing either would break every existing call site.

## Encoders

Requiring this namespace installs cheshire encoders as a side effect, so anything that generates JSON in the same process gets them:

| Type | Rendered as |
|---|---|
| `java.time.ZonedDateTime` | `util.time.zdt/->iso8601`, always 24 characters |
| `java.time.LocalDate` | `str`, e.g. `2026-12-20` |
| `inet.data.ip.IPAddress` | `str`, e.g. `10.0.0.1` |
| `inet.data.ip.IPNetwork` | `str`, e.g. `10.0.0.0/8` |
| `inet.data.dns.DNSDomain` | `str`, e.g. `example.com` |

`ZonedDateTime` goes through `->iso8601` rather than `str`. `ZonedDateTime/toString` appends a bracketed zone id that PostgreSQL cannot cast, and `Instant/toString` omits trailing zeros, so the same kind of value renders at two different widths; variable width breaks fixed-width parsing and makes the strings sort wrongly against each other. `LocalDate` keeps `str`, which is already fixed-width, zone-free and castable.

## API documentation

The full API reference is embedded in the JAR as Markdown via [codox-md](https://github.com/dcj/codox-md), and is discoverable at runtime through [clj-doc-browse](https://github.com/dcj/clj-doc-browse):

```clojure
(require '[doc.browse :as docs])

(docs/print-doc "util.json")
```

## License

[Eclipse Public License 1.0](../LICENSE) &mdash; Copyright (c) 2026 Clark Communications Corporation
