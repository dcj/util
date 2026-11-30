(ns util.json
  "JSON conversion and I/O"
  (:require
   [inet.data.ip :as ip]
   [inet.data.dns :as dns]
   [util.time.zdt :as zdt]
   [cheshire.core :as cheshire]
   [cheshire.generate]
   [clojure.java.io :as io])
  (:import com.fasterxml.jackson.core.JsonGenerator))


(defn ->edn
  "Returns parsed JSON as EDN, keywordized by default, set optional 2nd arg to false for string keys"
  ([json]
   (->edn json true))
  ([json keywordize?]
   (cheshire/parse-string json keywordize?)))


(defn file->edn
  "Reads file, returns parsed JSON as EDN, keywordized by default, set optional 2nd arg to false for string keys"
  ([file]
   (file->edn file true))
  ([file keywordize?]
   (with-open [r (-> file io/file io/reader)]
     (-> r
         slurp
         (->edn keywordize?)))))


;; ->iso8601 rather than str. Going through t/instant already avoided the worst
;; of ZonedDateTime/toString, the bracketed zone id that PostgreSQL cannot cast,
;; but Instant/toString still omits trailing zeros, so the same kind of value
;; renders as 2019-12-15T17:22Z or 2019-12-15T17:22:30.500Z. Variable width
;; breaks fixed-width parsing and makes the strings sort wrongly against each
;; other. ->iso8601 is always 24 characters.
;;
;; The LocalDate encoder below keeps str on purpose: LocalDate/toString is
;; already fixed-width, zone-free and castable.
(cheshire.generate/add-encoder
 java.time.ZonedDateTime
 (fn [^java.time.ZonedDateTime zdt ^JsonGenerator jg]
   (.writeString jg (zdt/->iso8601 zdt))))


(cheshire.generate/add-encoder
 java.time.LocalDate
 (fn [^java.time.LocalDate date ^JsonGenerator jg]
   (.writeString jg (str date))))


(cheshire.generate/add-encoder
 inet.data.dns.DNSDomain
 (fn [c jsonGenerator]
   (.writeString jsonGenerator (str c))))


(cheshire.generate/add-encoder
 inet.data.ip.IPAddress
 (fn [c jsonGenerator]
   (.writeString jsonGenerator (str c))))


(cheshire.generate/add-encoder
 inet.data.ip.IPNetwork
 (fn [c jsonGenerator]
   (.writeString jsonGenerator (str c))))


(defn ->json
  "Returns JSON string, prettyprinted by default, set optional 2nd arg to false to forego prettyprinting"
  ([edn]
   (->json true edn))
  ([pretty? edn]
   (cheshire/generate-string edn {:pretty pretty?})))


(defn ->file
  "Writes JSON to file, prettyprinted by default, set optional 3rd arg to false to forego prettyprinting"
  ([edn file]
   (->file edn file true))
  ([edn file pretty?]
   (->> edn
        (->json pretty?)
        (spit file))))
