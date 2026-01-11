(ns datomic-docker
  (:require [babashka.cli :as cli]
            [babashka.process :as process]
            [clojure.string :as str]))

(defn die
  "Print message to stderr and exit with code 1."
  [& args]
  (binding [*out* *err*]
    (apply println args))
  (System/exit 1))

(defn expand-template
  "Read a template file and expand ${VAR} placeholders with environment variables."
  [template-path]
  (let [template (slurp template-path)]
    (str/replace template #"\$\{([^}]+)\}"
                 (fn [[_ var-name]]
                   (or (System/getenv var-name)
                       (die "Environment variable not set:" var-name))))))

(defn transactor
  [_opts]
  (let [storage (or (System/getenv "DATOMIC_STORAGE")
                    (die "DATOMIC_STORAGE environment variable not set"))
        valid-storages #{"dev" "sql" "ddb" "cass"}
        _ (when-not (valid-storages storage)
            (die "Invalid DATOMIC_STORAGE value:" storage
                 "- must be one of:" (str/join ", " valid-storages)))
        template-path (str "/opt/datomic/conf/transactor-" storage ".properties.template")
        output-path "/opt/datomic/conf/transactor.properties"
        expanded (expand-template template-path)]
    (spit output-path expanded)
    (process/exec "/bin/sh" "/opt/datomic/bin/transactor" output-path)))

(defn peer-server
  [_opts]
  (let [access-key (or (System/getenv "DATOMIC_PEER_ACCESS_KEY")
                       (die "DATOMIC_PEER_ACCESS_KEY environment variable not set"))
        secret (or (System/getenv "DATOMIC_PEER_SECRET")
                   (die "DATOMIC_PEER_SECRET environment variable not set"))
        database (or (System/getenv "DATOMIC_PEER_DATABASE")
                     (die "DATOMIC_PEER_DATABASE environment variable not set"))]
    (process/exec "/bin/sh" "/opt/datomic/bin/run" "peer-server"
                  "-a" (str access-key "," secret)
                  "-d" (str "datomic," database))))

(defn help
  [_opts]
  (println "datomic-docker - Datomic Docker container entrypoint")
  (println)
  (println "Commands:")
  (println "  transactor   Start the Datomic transactor")
  (println "               Requires DATOMIC_STORAGE env var (dev, sql, ddb, or cass)")
  (println "               Expands /opt/datomic/conf/transactor-$DATOMIC_STORAGE.properties.template")
  (println)
  (println "  peer-server  Start the Datomic peer server")
  (println "               Requires DATOMIC_PEER_ACCESS_KEY, DATOMIC_PEER_SECRET,")
  (println "               and DATOMIC_PEER_DATABASE env vars")
  (println)
  (println "  help         Show this help message"))

(def table
  [{:cmds ["transactor"] :fn transactor}
   {:cmds ["peer-server"] :fn peer-server}
   {:cmds ["help"] :fn help}
   {:cmds [] :fn help}])

(defn -main [& args]
  (cli/dispatch table args))
