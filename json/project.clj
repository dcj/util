(defproject

  com.dcj.util/json

  "1.0.7.3-SNAPSHOT"

  :description "JSON conversion and I/O utilities"

  :clean-targets ["pom.xml"]

  :dependencies [[org.clojure/clojure "1.11.1"]
                 ;; [tick "0.4.23-alpha"]
                 ;; tick 1.0 to match com.dcj.util/time, which the ZonedDateTime
                 ;; encoder now uses. Two tick versions on one classpath resolve
                 ;; to one of them and the loser's namespaces vanish.
                 [tick "1.0"]
                 [com.dcj.util/time "1.5.0-SNAPSHOT"]
                 [cheshire "5.10.2"]
                 [com.dcj/inet.data "0.5.9-SNAPSHOT"]
                 ]

  :repositories {"snapshots"
               {:url "https://repo.deps.co/aircraft-noise/snapshots"
                :username :env/deps_key
                :password :env/deps_secret}}

  :codox {:output-path "resources/doc/api"}

  )
