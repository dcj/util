<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# com.dcj/util-http

[![Clojars Project](https://img.shields.io/clojars/v/com.dcj/util-http.svg)](https://clojars.org/com.dcj/util-http)
[![md-docs](https://img.shields.io/badge/md--docs-included-green)](https://github.com/dcj/codox-md)
[![build-provenance](https://img.shields.io/badge/build--provenance-included-blue)](https://github.com/dcj/build-provenance)

HTTP utilities on [clj-http](https://github.com/dakrone/clj-http): URL paths, status codes, downloads and archive extraction.

## Install

`deps.edn`:

```clojure
{:deps {com.dcj/util-http {:mvn/version "1.1.0"}}}
```

## util.http

```clojure
(require '[util.http :as http])

(http/url-string [:api "v1" :flights 42])
;;=> "api/v1/flights/42"

(http/head-success? "https://example.com/data.zip")

(http/copy-uri-to-file "https://example.com/data.csv" "data.csv")
(http/download-unzip "https://example.com/archive.zip" "/tmp/extracted")

;; Response header dates, parsed, with nil for anything unparseable
(http/add-parsed-header-times (:headers response))
```

`url-string` takes a sequential collection of segments or a single segment, and a segment may be a string, anything named, or anything at all.

## util.http.status

```clojure
(require '[util.http.status :as status])

(status/range 404)                        ;=> 4
(status/in-range? 2 204)                  ;=> true
(status/get-name 404)                     ;=> "Not Found"
(status/get-description 404)
(status/get-code-name-description 404)    ;=> {:code 404, :name "Not Found", :description "..."}
(get status/code->name-description-map 418)
```

`util.http.status` shadows `clojure.core/range`, so alias the namespace rather than referring it wholesale.

## API documentation

The full API reference is embedded in the JAR as Markdown via [codox-md](https://github.com/dcj/codox-md), and is discoverable at runtime through [clj-doc-browse](https://github.com/dcj/clj-doc-browse):

```clojure
(require '[doc.browse :as docs])

(docs/print-doc "util.http")
(docs/print-doc "util.http.status")
```

## License

[Eclipse Public License 1.0](../LICENSE) &mdash; Copyright (c) 2026 Clark Communications Corporation
