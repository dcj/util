<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# com.dcj/util-config

[![Clojars Project](https://img.shields.io/clojars/v/com.dcj/util-config.svg)](https://clojars.org/com.dcj/util-config)
[![md-docs](https://img.shields.io/badge/md--docs-included-green)](https://github.com/dcj/codox-md)
[![build-provenance](https://img.shields.io/badge/build--provenance-included-blue)](https://github.com/dcj/build-provenance)

Read configuration from the environment and from EDN files, on [environ](https://github.com/weavejester/environ).

## Install

`deps.edn`:

```clojure
{:deps {com.dcj/util-config {:mvn/version "1.1.1"}}}
```

## Usage

```clojure
(require '[util.config :as config])

(config/env-var-defined? :database-url)
;;=> true

;; environ's lookup, with a default, and with "true"/"false" read as booleans
(config/get-env-var :feature-enabled)        ;=> true   (from "true")
(config/get-env-var :missing "fallback")     ;=> "fallback"

;; An EDN file named by an environment variable
(config/get-edn-file-from-env-var :app-config-file)

;; Replace keyword values in a map with their environment lookup
(config/resolve-env-var-values {:host :db-host :port :db-port :timeout 30})
;;=> {:host "db.example.com", :port "5432", :timeout 30}
```

`get-env-var` converts the four strings `"true"`, `"TRUE"`, `"false"` and `"FALSE"` to booleans and returns anything else unchanged. Every other value stays the string environ returned, including numbers: `:db-port` above is `"5432"`, not `5432`.

## API documentation

The full API reference is embedded in the JAR as Markdown via [codox-md](https://github.com/dcj/codox-md), and is discoverable at runtime through [clj-doc-browse](https://github.com/dcj/clj-doc-browse):

```clojure
(require '[doc.browse :as docs])

(docs/print-doc "util.config")
```

## License

[Eclipse Public License 1.0](../LICENSE) &mdash; Copyright (c) 2026 Clark Communications Corporation
