(ns riding-scraper
    (:require [clj-http.client :as client]
      [clojure.data.csv :as csv]
      [clojure.string :as s :refer [upper-case blank? split trim ends-with? includes? lower-case]]
      [clojure.java.io :refer [file as-relative-path]]
      [clojure.data.json :refer [read-str write-str]]))

(def headers
  [:generation :dex-no :species :land-behaviour :liquid-behaviour :air-behaviour :land-speed :land-acceleration
   :land-skill :land-jump :land-stamina :liquid-speed :liquid-acceleration :liquid-skill :liquid-jump :liquid-stamina
   :air-speed :air-acceleration :air-skill :air-jump :air-stamina])

(def behaviour-keys
  {"Jet"       "cobblemon:air/jet"
   "Bird"      "cobblemon:air/bird"
   "UFO"       "cobblemon:air/hover"
   "Hover"     "cobblemon:air/hover"
   "Rocket"    "cobblemon:air/rocket"
   "Standard"  "cobblemon:land/horse"
   "Basic"     "cobblemon:land/horse"
   "Vehicle"   "cobblemon:land/vehicle"
   "Minekart"  "cobblemon:land/minekart"
   "Submarine" "cobblemon:liquid/submarine"
   "Burst"     "cobblemon:liquid/burst"
   "Dolphin"   "cobblemon:liquid/dolphin"
   "Boat"      "cobblemon:liquid/boat"})

(def grade-ranges
  {"D" "0-20"
   "C" "21-40"
   "B" "41-60"
   "A" "61-80"
   "S" "81-100"})

(defn csv->map
      "Takes a series of CSV rows and returns a map of the columns with the header as the key"
      [csv-data]
      (let [data (drop 3 csv-data)]
           (map zipmap (repeat headers) data)))

(defn concat-keyword
      "Takes two keywords or strings and returns a keyword with them concatenated with a hyphen"
      [a b]
      (keyword (str a "-" b)))

(defn condense-behaviour
      "
      Takes a map and creates a new nested map that we can parse easier.
      This will do nothing if a behaviour type is not present

      Ex:
      (condense-behaviour {:air-behaviour \"Boat\" :air-speed \"B\"} \"air\")
        => {:air {:behaviour \"Boat\" :skills {:speed \"B\"}}
      "
      [data type]
      (if (= "N/A" (get data (concat-keyword type "behaviour")))
        data
        (assoc data (keyword type)
               {:behaviour (get data (concat-keyword type "behaviour"))
                :stats     {:speed        (get data (concat-keyword type "speed"))
                            :acceleration (get data (concat-keyword type "acceleration"))
                            :skill        (get data (concat-keyword type "skill"))
                            :jump         (get data (concat-keyword type "jump"))
                            :stamina      (get data (concat-keyword type "stamina"))}})))

(defn drop-flat-behaviour-keys
      "Remove the original flat keys (e.g., -behaviour, -speed, -acceleration,
       -skill, -jump, -stamina) for the given type after condensing them into
       a nested structure."
      [data type]
      (-> data
          (dissoc (concat-keyword type "behaviour"))
          (dissoc (concat-keyword type "speed"))
          (dissoc (concat-keyword type "acceleration"))
          (dissoc (concat-keyword type "skill"))
          (dissoc (concat-keyword type "jump"))
          (dissoc (concat-keyword type "stamina"))))

(defn replace-if-equals
      "Replaces a value in a map with a new value if the current value is equal to some value that is provided"
      [map key old-val new-val]
      (update map key #(if (= % old-val) new-val %)))

(defn sanitize-riding-stats
      "Normalizes empty stat grades with a default 'C' grading."
      [data type]
      (if (nil? (get data (keyword type)))
        data
        (assoc-in data [(keyword type) :stats]
                  (-> (get-in data [(keyword type) :stats])
                      (replace-if-equals :speed "" "C")
                      (replace-if-equals :acceleration "" "C")
                      (replace-if-equals :skill "" "C")
                      (replace-if-equals :jump "" "C")
                      (replace-if-equals :stamina "" "C")))))

(defn name->form
      "Extract the form name(s) from a bracketed suffix in `name` and join them with hyphens.
       Examples:
       - \"Species [Alpha]\" => \"Alpha\"
       - \"Species [Mega] [X]\" => \"Mega-X\"
       Returns nil when no bracketed form is present or the result is blank."
      [name]
      (let [form (->> (re-seq #"\[([^\[\]]+)\]" name)
                      (map second)
                      (clojure.string/join "-"))]
           (if (blank? form) nil form)))

(defn name->species
      "Return the base species from `name` by taking the portion before the first \"[\".
       Trims surrounding whitespace.
       Example: \"Species [Alpha]\" => \"Species\"."
      [name]
      (-> (split name #"\[")
          (first)
          (trim)))

(defn name->species-form
      "Derive a map with the species and an optional form from the name. If there's no form, it's nil."
      [name]
      {:species (name->species name)
       :form    (name->form name)})

(defn sanitize-riding-data
      "Normalize a single entity's riding data map.
       - Nests flat behaviour/stat fields for \"air\", \"land\", and \"liquid\" into
         :air, :land, and :liquid submaps, respectively.
       - Replaces empty stat grades (\"\") in those sections with the default \"C\".
       - Removes the original flat keys after nesting.
       - Merges in {:species ..., :form ...} derived from the original (:species data) string.
       Returns the transformed data map."
      [data]
      (-> data
          (condense-behaviour "air")
          (sanitize-riding-stats "air")
          (drop-flat-behaviour-keys "air")
          (condense-behaviour "land")
          (sanitize-riding-stats "land")
          (drop-flat-behaviour-keys "land")
          (condense-behaviour "liquid")
          (sanitize-riding-stats "liquid")
          (drop-flat-behaviour-keys "liquid")
          (merge (name->species-form (:species data)))))

(defn fetch-csv
      "Fetch and parse the riding data CSV"
      []
      (let [url "https://docs.google.com/spreadsheets/u/1/d/1YhQlnH6m-tlkVbopIg5KLV8BFaaDCgZNkx3dIAy5PZ0/export?format=csv&id=1YhQlnH6m-tlkVbopIg5KLV8BFaaDCgZNkx3dIAy5PZ0&gid=50216943"]
           (->> (client/get url)
                (:body)
                (csv/read-csv))))

(defn stats->json [stats-data]
      {:stats {:SPEED        (get grade-ranges (:speed stats-data))
               :ACCELERATION (get grade-ranges (:acceleration stats-data))
               :SKILL        (get grade-ranges (:skill stats-data))
               :JUMP         (get grade-ranges (:jump stats-data))
               :STAMINA      (get grade-ranges (:stamina stats-data))}})

(defmulti behaviour-type->json identity)

(defmethod behaviour-type->json :default [type]
           (when-let [key (get behaviour-keys type)]
                     {:key key}))

(defmethod behaviour-type->json "Basic" [type]
           (when-let [key (get behaviour-keys type)]
                     {:key key
                      :canJump false
                      :canSprint false}))

(defn behaviour->json
      "Convert a single behaviour map into a JSON-ready structure.
       - Expects `behaviour-data` like {:behaviour \"...\" :stats {:speed \"A\" ...}}.
       - Resolves a stable key via `behaviour-keys`; returns nil if behaviour is unknown.
       - Translates letter grades to numeric ranges via `grade-ranges`."
      [behaviour-data]
      (let [behaviour (:behaviour behaviour-data)
            behaviour-json (behaviour-type->json behaviour)
            stats (:stats behaviour-data)
            stats-json (stats->json stats)]
           (when (and behaviour-json stats-json)
                 (merge behaviour-json stats-json))))

(defn assoc-behaviour
      "Conditionally assoc a behaviour block into the accumulator `map`.
       - `species-data` may contain behaviour entries under keys like :air, :land, :liquid.
       - `behaviour` is the keyword to read (e.g., :air).
       - When present and valid, associates under an upper-cased key (e.g., :AIR).
       Returns the updated map or the original map if nothing was added."
      [map species-data behaviour]
      (let [behaviour-data (get species-data behaviour)
            behaviour-json (behaviour->json behaviour-data)]
           (if (and behaviour-data behaviour-json)
             (assoc map (keyword (upper-case (name behaviour))) behaviour-json)
             map)))

(defn behaviours->json
      "Assemble the behaviours section for a species in the expected JSON schema.
       Builds a map of available behaviours (:AIR, :LAND, :LIQUID) using `assoc-behaviour`.
       Wraps the result as {:riding {:behaviours {...}}}. Returns nil when no behaviours exist."
      [species-data]
      (let [behaviours
            (-> {}
                (assoc-behaviour species-data :air)
                (assoc-behaviour species-data :land)
                (assoc-behaviour species-data :liquid))]
           (when (not-empty behaviours)
                 {:riding {:behaviours behaviours}})))

(defn get-file-for-species
      "Return the first JSON file from `files` whose name matches `species`.
       - Only considers files whose names end with \".json\".
       - Normalizes `species` by lower-casing and removing spaces, underscores, colons, dots, and hyphens.
       - Selects the first file whose name contains the normalized species token.
       Returns a java.io.File or nil if no match is found."
      [species files]
      (->> files
           (filter #(ends-with? (.getName %) ".json"))
           (filter #(includes? (.getName %) (s/replace (lower-case species) #"([ _:\.\-]+)" "")))
           (first)))

(defn read-species-json
      "Read a species JSON file from disk and parse it into Clojure data.
       - Accepts a java.io.File or path-like input.
       - Parses JSON with keywordized keys.
       Returns a Clojure map representing the species JSON."
      [file]
      (-> (slurp file)
          (read-str :key-fn keyword)))

(defn dissoc-in
      "Recursively dissociate an entry from a map.
       - Cleans up any now-empty maps along the path.
       - If the path doesn't exist or an intermediate value isn't a map, returns `m` unchanged.
       Returns the updated map."
      [m [k & ks]]
      (if ks
        (let [submap (get m k)]
             (if (map? submap)
               (let [updated (dissoc-in submap ks)]
                    (if (empty? updated)
                      (dissoc m k)       ;; remove the key entirely if submap is now empty
                      (assoc m k updated)))
               m)) ;; if the path doesn't exist or isn't a map, leave unchanged
        (dissoc m k)))

(defn deep-merge
      "Recursively merge a series of maps"
      [& maps]
      (if (every? map? maps)
        (apply merge-with deep-merge maps)
        (last maps)))

(defn sanitize-old-riding-json
      "Remove old redundant riding fields and ensure a default seat is present.
       - Drops [:riding :behaviours], [:riding :behaviour], and [:riding :stats].
       - Ensures [:riding :seats] is non-empty; if missing/empty, sets to
         [{:offset {:x 0 :y 0 :z 0}}].
       Returns the sanitized JSON map."
      [json-data]
      (let [sanitized (-> json-data
                          (dissoc-in [:riding :behaviours])
                          (dissoc-in [:riding :behaviour])
                          (dissoc-in [:riding :stats]))]
           (if (not-empty (get-in sanitized [:riding :seats]))
             sanitized
             (assoc-in sanitized [:riding :seats] [{:offset {:x 0 :y 0 :z 0}}]))))

(defn apply-riding-data
      "Apply computed `riding-data` to an existing species JSON structure.
       - First sanitizes old/legacy riding fields.
       - If `form` is non-nil, updates the matching entry in :forms (by :name) recursively.
       - Otherwise, shallow-merges `riding-data`'s :riding into existing :riding.
       Returns the updated species JSON map."
      [json-data riding-data form]
      (let [sanitized-json-data (sanitize-old-riding-json json-data)]
           (if form
             (assoc sanitized-json-data :forms (map #(if (= (:name %) form) (apply-riding-data % riding-data nil) %) (:forms sanitized-json-data)))
             (let [old-riding-json-data (:riding sanitized-json-data)
                   new-riding-json-data (get-in riding-data [:riding])]
                  (assoc sanitized-json-data :riding (merge old-riding-json-data new-riding-json-data))))))

(def sort-order
  [:implemented :nationalPokedexNumber :name :primaryType :secondaryType :maleRatio :height :weight
   :pokedex :labels :aspects :abilities :eggGroups :baseStats :evYield :baseExperienceYield :experienceGroup :catchRate
   :eggCycles :baseFriendship :baseScale :hitbox :riding :behaviour :drops :moves :preEvolution :evolutions
   :forms :hp :attack :defence :special_attack :special_defence :speed])

(defn key-comparator
      "Create a comparator for map keys using a preferred order.
       - `ordered-keys`: sequence of keys that defines priority.
       Ordering rules:
       - Keys present in `ordered-keys` are ordered by their index and come first.
       - Keys not in `ordered-keys` come after known keys and are compared via `compare`.
       Returns a two-arg comparator suitable for use with `sorted-map-by`.

       We use this so that we can maintain reasonable order in the JSON documents/
       "
      [ordered-keys]
      (let [key->index (zipmap ordered-keys (range))]
           (fn [k1 k2]
               (let [i1 (get key->index k1 ::unknown)
                     i2 (get key->index k2 ::unknown)]
                    (cond
                      ;; both known — compare by index
                      (and (number? i1) (number? i2)) (compare i1 i2)
                      ;; only k1 is known — it goes first
                      (number? i1) -1
                      ;; only k2 is known — it goes first
                      (number? i2) 1
                      ;; both unknown — compare naturally
                      :else (compare k1 k2))))))

(defn recursive-sort-map
      "Recursively sort a map and any nested maps using the comparator `cmp`.
       - Returns a `sorted-map-by` at each map level.
       - If a value is a map, sorts it recursively.
       - If a value is a sequential collection, maps over its elements, and
         recursively sorts any maps inside; the collection is returned as a vector.
       - Non-map, non-sequential values are left unchanged."
      [cmp m]
      (letfn [(sort-entry [entry]
                          (let [[k v] entry]
                               [k (cond
                                    (map? v) (recursive-sort-map cmp v)
                                    (sequential? v) (mapv #(if (map? %) (recursive-sort-map cmp %) %) v)
                                    :else v)]))]
             (into (sorted-map-by cmp)
                   (map sort-entry m))))

(defn riding-data->cobblemon-json [riding-data files]
      (let [file-for-species (get-file-for-species (:species riding-data) files)
            file-json (read-species-json file-for-species)
            modified-file-json (apply-riding-data file-json (:json riding-data) (:form riding-data))]
           {:new-file-json modified-file-json :file file-for-species}))

(defn collapse-json [updates]
      (->> updates
           (map :new-file-json)
           (reduce deep-merge)
           (recursive-sort-map (key-comparator sort-order))
           (#(write-str % :indent true :escape-slash false))))

(defn get-file-updates
      "This is the meat of the script.
       Starting by grabbing the CSV data, this pipeline will continuously append data and eventually
       collapse itself into a map of files and the updated JSON contents to write.

       Pipeline:
       - Coerce the CSV data into a Clojure data structure
       - Sanitize the data into a more friendly format for editing
       - Keep entries that have at least one behaviour (:air/:land/:liquid).
       - Convert to JSON-ready behaviours (behaviours->json).
       - Resolve the target file for the species, read existing JSON, and apply riding data
         (respecting form-specific updates when present).
       - Collapse the data into just the file and new updates, and group results by :file.
       - Merge all updates into a single text blob
       Returns a map: java.io.File -> string"
      [csv files]
      (let [file-updates (->> csv
                              (csv->map)
                              (map sanitize-riding-data)
                              (filter #(or (:air %) (:land %) (:liquid %)))
                              (map #(assoc % :json (behaviours->json %)))
                              (filter #(:json %))
                              (map #(riding-data->cobblemon-json % files))
                              (group-by :file))]
           (update-vals file-updates collapse-json)))

(defn -main []
      (let [path "../../common/src/main/resources/data/cobblemon/species"
            files (file-seq (file path))
            csv (fetch-csv)
            updates (get-file-updates csv files)]
        (println updates)
        (doseq [[file contents] updates]
          (println "Spitting")
          (spit file contents))))