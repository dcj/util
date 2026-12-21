(ns util.ddl
  "SQL DDL utils")

(defn text-columns
  "Returns vector of subvectors, each subvector containing the column and the :text data type specifier"
  [column-vec]
  (->> column-vec
       (mapv #(vector % :text))))

(defn tbd-columns
  "Returns vector of subvectors, each subvector contains the column, intended for subsequently manually adding/editing the data type specifier"
  [column-vec]
  (->> column-vec
       (mapv vector)))

(defn create-table-preface
  "Prints the opening line of a CREATE TABLE statement to `*out*`."
  [schema-name table-name]
  (println (str "CREATE TABLE "
                schema-name
                "."
                table-name
                " (")))

  ;; (println (str "CREATE TABLE \""
  ;;                   schema-name
  ;;                   "\".\""
  ;;                   table-name
  ;;                   "\" (")))

(defn create-table-epilogue
  "Prints the closing lines of a CREATE TABLE statement to `*out*`.

  With an owner, closes with WITH (OIDS=false) and an ALTER TABLE OWNER TO.
  With `nil`, closes with `);` alone."
  ([schema-name table-name]
   (create-table-epilogue schema-name table-name "postgres"))
  ([schema-name table-name owner]
   (println (if owner
              (str ")\nWITH (OIDS=false);\nALTER TABLE \""
                   schema-name
                   "\".\""
                   table-name
                   "\" OWNER TO \""
                   owner
                   "\";")
              ");"))))

(defn default-column-datatypes
  "PostgreSQL's type name for the given data-type specifier keyword.

  Throws IllegalArgumentException on a specifier it does not know, rather than
  emitting a column with no type."
  [key]
  (case key
    :bool "bool"
    :text "text"
    :smallint "smallint"
    :integer "integer"
    :integer-array "integer[]"
    :bigint "bigint"
    :bigint-array "bigint[]"
    :decimal "decimal"
    :numeric "numeric"
    :rating-numeric "numeric(2,1)"
    :real "real"
    :double-precision "double precision"
    :serial "serial"
    :serial-pk "serial primary key"
    :bigserial "bigserial"
    :bigserial-pk "bigserial primary key"
    :timestamp-now "timestamp(6) NOT NULL DEFAULT now()"
    :timestamp "timestamp"
    :varchar "varchar"
    :pk "primary key"
    :primary-key "primary key"
    :!null "NOT NULL"
    :not-null "NOT NULL"
    :date "date"
    :float4 "float4"
    :float8 "float8"
    :uuid "uuid"
    :uuid-array "uuid[]"
    :json "json"
    :hstore "\"public\".\"hstore\""
    :lat-long-numeric "numeric(9,6) DEFAULT NULL::numeric"
    :timezone-numeric "numeric(4,2)"))

(defn create-table-column
  "Prints one column's DDL to `*out*`, followed by `last-char`.

  `column-datatypes-fn` is any one-argument lookup from a data-type specifier
  keyword to PostgreSQL's type name, and defaults to `default-column-datatypes`."
  ([format-map]
   (create-table-column format-map nil #'default-column-datatypes))
  ([format-map last-char]
   (create-table-column format-map last-char #'default-column-datatypes))
  ([{:keys [column column-data-type]} last-char column-datatypes-fn]
   (println (str "\t"
                 (clojure.core/name column)
                 " "
                 (column-datatypes-fn column-data-type)
                 last-char))))

(defn create-table
  "Prints a CREATE TABLE statement for `table-spec` to `*out*`.

  The last column carries no trailing comma. It used to: every column got one,
  so the statement closed on `now(),\\n)` and PostgreSQL rejected the whole
  thing as a syntax error. `create-table-column` still takes the separator as
  an argument, so a caller composing its own statement decides for itself."
  [{:keys [schema table owner columns]}]
  (create-table-preface schema table)
  (let [last-index (dec (count columns))]
    (doseq [[i column] (map-indexed vector columns)]
      (create-table-column column (when (< i last-index) ","))))
  (create-table-epilogue schema table owner))







