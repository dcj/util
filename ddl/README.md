<!--
SPDX-FileCopyrightText: 2026 Clark Communications Corporation
SPDX-License-Identifier: EPL-1.0
-->

# com.dcj/util-ddl

[![Clojars Project](https://img.shields.io/clojars/v/com.dcj/util-ddl.svg)](https://clojars.org/com.dcj/util-ddl)
[![md-docs](https://img.shields.io/badge/md--docs-included-green)](https://github.com/dcj/codox-md)
[![build-provenance](https://img.shields.io/badge/build--provenance-included-blue)](https://github.com/dcj/build-provenance)

Generate PostgreSQL `CREATE TABLE` DDL from Clojure data.

## Install

`deps.edn`:

```clojure
{:deps {com.dcj/util-ddl {:mvn/version "1.1.0"}}}
```

## Usage

These functions **print** their DDL to `*out*` and return `nil`. Capture it with `with-out-str`.

```clojure
(require '[util.ddl :as ddl])

(print (with-out-str
         (ddl/create-table
          {:schema "public"
           :table "widget"
           :owner "postgres"
           :columns [{:column :id   :column-data-type :serial-pk}
                     {:column :name :column-data-type :text}]})))
```

```sql
CREATE TABLE public.widget (
	id serial primary key,
	name text
)
WITH (OIDS=false);
ALTER TABLE "public"."widget" OWNER TO "postgres";
```

Pass `:owner nil` to end the statement at `);` with no `ALTER TABLE`.

### Column helpers

```clojure
(ddl/text-columns [:a :b])    ;=> [[:a :text] [:b :text]]
(ddl/tbd-columns  [:a :b])    ;=> [[:a] [:b]]
```

`tbd-columns` is for pasting into a file and filling the data type in by hand.

### Data types

`default-column-datatypes` maps a specifier keyword to PostgreSQL's type name, and throws `IllegalArgumentException` on a specifier it does not know rather than emitting a column with no type. `create-table-column` takes a replacement lookup as its third argument, so a project can add its own:

```clojure
(ddl/create-table-column {:column :geom :column-data-type :geography}
                         ","
                         #(case %
                            :geography "geography(Point,4326)"
                            (ddl/default-column-datatypes %)))
```

Any one-argument function will do, a map included.

## API documentation

The full API reference is embedded in the JAR as Markdown via [codox-md](https://github.com/dcj/codox-md), and is discoverable at runtime through [clj-doc-browse](https://github.com/dcj/clj-doc-browse):

```clojure
(require '[doc.browse :as docs])

(docs/print-doc "util.ddl")
```

## License

[Eclipse Public License 1.0](../LICENSE) &mdash; Copyright (c) 2026 Clark Communications Corporation
