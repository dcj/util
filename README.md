<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# com.dcj util libraries

A monorepo of small Clojure libraries, each released independently to Clojars under the `com.dcj` group.

| Library | Coordinate | Version |
|---|---|---|
| [time](time/) | [`com.dcj/util-time`](https://clojars.org/com.dcj/util-time) | 2.4.0 |
| [edn](edn/) | [`com.dcj/util-edn`](https://clojars.org/com.dcj/util-edn) | 1.1.0 |
| [config](config/) | [`com.dcj/util-config`](https://clojars.org/com.dcj/util-config) | 1.1.0 |
| [yaml](yaml/) | [`com.dcj/util-yaml`](https://clojars.org/com.dcj/util-yaml) | 1.1.0 |
| [http](http/) | [`com.dcj/util-http`](https://clojars.org/com.dcj/util-http) | 1.1.0 |
| [ddl](ddl/) | [`com.dcj/util-ddl`](https://clojars.org/com.dcj/util-ddl) | 1.1.0 |
| [json](json/) | [`com.dcj/util-json`](https://clojars.org/com.dcj/util-json) | 1.1.0 |

Each library's own README covers its API. Namespaces are unchanged by the move to these coordinates: `util.time.zdt` is still `util.time.zdt`.

## Coordinates changed with this release

These libraries were `com.dcj.util/<name>` and resolved from a private repository. They are now `com.dcj/util-<name>` on Clojars, so a consumer needs no credentials and gets a version number that means one fixed set of bytes.

```clojure
;; was
com.dcj.util/time {:mvn/version "2.3.0"}
com.dcj.util/edn  {:mvn/version "1.0.6-SNAPSHOT"}

;; now
com.dcj/util-time {:mvn/version "2.4.0"}
com.dcj/util-edn  {:mvn/version "1.1.0"}
```

## Libraries still on Leiningen

`clojure`, `configfile`, `convert`, `counter`, `debug`, `facter`, `introspect`, `logging`, `map`, `ncounter`, `phonenumber`, `puppet` and `uuid` still carry a `project.clj` and have had no release since 1.0.5. `configfile`'s own description names `config` as its replacement.

## Working in this repository

Each library directory is a self-contained deps.edn project. Run its commands from inside it:

```bash
cd time
clojure -M:test                 # kaocha
clojure -T:build ci             # test, build the jar, check the jar
clojure -T:build install        # into ~/.m2, for a sibling to resolve
```

`build/` holds the build program every library shares and the single place its build dependency versions are set. Each library's `build.clj` supplies its coordinate, version and description, and delegates to `monorepo.build`.

Releasing is in [RELEASING.md](RELEASING.md).

## License

[Eclipse Public License 1.0](LICENSE) &mdash; Copyright (c) 2026 Clark Communications Corporation
