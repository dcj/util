(ns util.config
  "Read configuration via environ"
  (:require [util.edn]
            [environ.core :refer [env]]))

(defn env-var-defined?
  "Is the given environment variable defined? Looked up through environ/env.

  Presence, not truth: an empty string and the string \"false\" are both
  defined."
  [env-var]
  (-> env-var
      env
      nil?
      not))

(defn ^:private str-t-f->boolean
  "Converts the four strings \"true\", \"TRUE\", \"false\" and \"FALSE\" to
  booleans, and returns every other input unchanged."
  [s]
  (if-not (string? s)
    s
    (case s
      "true" true
      "TRUE" true
      "false" false
      "FALSE" false
      s)))

(defn get-env-var
  "environ/env with `not-found` if `env-var` is not defined.

  CONVERTS FOUR STRINGS TO BOOLEANS and nothing else: \"true\", \"TRUE\",
  \"false\" and \"FALSE\". Every other value is returned as the string environ
  gave, NUMBERS INCLUDED, so a variable set to `2` arrives as `\"2\"` and not
  as `2`. Parse it yourself where you want a number; the conversion a caller
  expects is not something the variable's name can tell them."
  ([env-var]
   (get-env-var env-var nil))
  ([env-var not-found]
   (if (env-var-defined? env-var)
     (-> env-var env str-t-f->boolean)
     not-found)))

(defn get-edn-file-from-env-var
  "Contents of the EDN file whose path `env-var` names, read through
  `util.edn/file->`.

  Throws IllegalArgumentException, \"Cannot open <nil> as a Reader\", when the
  variable is undefined: the nil reaches `io/reader`."
  [env-var]
  (-> env-var
      env
      util.edn/file->))

(defn resolve-env-var-values
  "Replaces each value in `m` that is a keyword with its environ/env lookup.

  Non-keyword values are left alone. A keyword naming an undefined variable
  becomes nil, and the lookup does NOT go through `get-env-var`, so the
  boolean conversion does not apply here."
  [m]
  (reduce-kv (fn [acc k v]
               (if (keyword? v)
                 (assoc acc k (env v))
                 (assoc acc k v)))
             (hash-map)
             m))
