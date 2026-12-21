(ns util.http
  "HTTP Utilities"
  (:require [clj-http.client :as http.client]
            [clojure.java.io :as io])
  (:import [org.apache.http.impl.cookie DateUtils DateParseException]
           [java.io File]))

(defn stringify
  "A path segment as a string: `name` for anything named, `str` otherwise."
  [segment]
  (cond
    (string? segment) segment
    (instance? clojure.lang.Named segment) (name segment)
    :else (str segment)))

(defn url-string
  "Returns a string representing the url path of the input.

  Takes a sequential collection of segments, or a single segment. A segment is
  a string, anything named, or anything at all: a number used to be a
  ClassCastException out of `name`, which is how an id in a path arrives."
  [url-vec]
  (if (sequential? url-vec)
    (->> url-vec (map stringify) (interpose "/") (apply str))
    (stringify url-vec)))

(defn response-map?
  "Predicate that attempts to verify that the given response map came from HTTP.  This is a total hack!"
  [hrm]
  (get hrm :status false))

(defn ^:private parse-header-date
  [date-string]
  (->> date-string
       parseDate
       (. DateUtils)))
;; (. DateUtils (parseDate date-string)))

;; Former name: filter-header-times
(defn get-header-times
  "Returns HTTP response headers that contain date-times, [:date :expires :last-modified]"
  [header-map]
  (select-keys header-map [:date :expires :last-modified]))

;; Former name: parse-header-times
(defn add-parsed-header-times
  "Replaces value of [:date :expires :last-modified] keys with parsed value, and nil on DateParseException"
  [header-map]
  (apply merge
         (for [[k v] (get-header-times header-map)]
           (try
             {k (parse-header-date v)}
             (catch DateParseException _
               nil)))))

;; Moved to util.http.status
;; (defn status-range
;;   "Returns most significant digit of http-response-code, assumes 3 digit response codes"
;;   [http-response-code]
;;   (quot http-response-code 100))

;; Moved to util.http.status
;; (defn status-in-range?
;;   "Returns true if the given HTTP-response-code begins with digit, an Integer."
;;   [digit http-response-code]
;;   (= digit (status-range http-response-code)))

(defn copy-uri-to-file
  [uri file]
  (with-open [out (io/output-stream file)]
    (io/copy (:body (http.client/get uri {:as :stream}))
             out)))

(defn download-unzip
  "Downloads the zip archive at `url` and extracts it under `dir`."
  [url dir]
  (with-open [stream (-> (http.client/get url {:as :stream})
                         :body
                         (java.util.zip.ZipInputStream.))]
    (loop [entry (.getNextEntry stream)]
      (when entry
        (let [save-path (str dir File/separatorChar (.getName entry))
              save-file (File. save-path)]
          (if (.isDirectory entry)
            (when-not (.exists save-file)
              (.mkdirs save-file))
            (let [parent (.getParentFile save-file)]
              (when-not (.exists parent) (.mkdirs parent))
              (io/copy stream save-file)))
          (recur (.getNextEntry stream)))))))

(defn head-success?
  [url]
  (-> url
      (http.client/head {:throw-exceptions false})
      http.client/success?))

;; https://stackoverflow.com/questions/11321264/saving-an-image-form-clj-http-request-to-file
;; https://stackoverflow.com/questions/32742744/how-to-download-a-file-and-unzip-it-from-memory-in-clojure
