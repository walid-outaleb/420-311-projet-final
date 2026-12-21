# Réponses aux questions d'exploration (Partie B — 20 points)

*Travail d'équipe — complète `EXPLORATION_NATHANAEL.md` (sections 1 à 3) et couvre l'ensemble des 10 sections de `docs/EXPLORATION.md` avec références exactes aux classes, méthodes et expériences.*

---

## 1. `model` — les données de la ville

1. **Voisins d'un nœud, `CityMap.neighbors` et les deux passes de `buildAdjacency`** :
   - On obtient les voisins d'un nœud via `CityMap.neighbors(int id)` qui renvoie directement `neighbors[id]` en $O(1)$ (`int[][]`, tableau de tableaux de primitives).
   - `CityMap.buildAdjacency(int nodeCount, List<Edge> edges)` procède en **deux passes** :
     - **Passe 1** : compte le degré de chaque nœud dans `int[] degree` (chaque arête incrémente `degree[a]` et `degree[b]`), puis alloue chaque ligne `adj[i] = new int[degree[i]]` à sa taille exacte.
     - **Passe 2** : remplit `adj[a][cursor[a]++] = b` et `adj[b][cursor[b]++] = a` à l'aide d'un tableau d'indices `cursor`.
   - **Pourquoi pas `List<List<Integer>>` ?** Chaque `Integer` est un objet boxé (16 octets + référence de 4–8 octets) et chaque `ArrayList` ajoute un en-tête objet et une surallocation de capacité ; ces objets dispersés dans le tas détruisent la localité cache du CPU. Avec `int[][]`, les voisins sont contigus en mémoire, sans *boxing* ni réallocation.

2. **Immuabilité de `CityMap`** :
   - Aucun *setter*, champs `final`, listes copiées avec `List.copyOf(...)` : cela garantit que la carte est **immuable après sa construction** (*thread-safe* par construction, aucune synchronisation requise pour la lire).
   - Tous les paquetages concurrents en profitent : **`agent`** (`Bus`, `Uber`), **`trip`** (`Roads`, `TripPlanner`, `ServiceArea`), **`engine`** (`Simulation`, `CustomerSpawner`) sur le thread du moteur et les threads de travail (`sim-worker-*`), ainsi que **`ui`** (`MapRenderer`, `SimulationPanel`) sur l'**EDT** (*Event Dispatch Thread*) de Swing.

3. **Arrêt, arrêt de correspondance et terminus** :
   - **Arrêt** : intersection desservie par au moins une ligne de bus → `CityMap.isStop(int id)` (vérifie `!linesAt(id).isEmpty()`).
   - **Arrêt de correspondance** : arrêt où se croisent au moins 2 lignes différentes → `CityMap.isTransferStop(int id)` (`linesAt(id).size() >= 2`).
   - **Terminus** : premier ou dernier nœud d'une ligne de bus (où le bus fait demi-tour) → `CityMap.terminals()` (ensemble des extrémités des lignes) / `CityMap.isTerminal(int id)`.

4. **Expérience (scénario par défaut, `seed = 42`)** :
   - À la fin du constructeur de `CityMap` : **811 nœuds** au total (dont **80 intersections** et **731 points de route**), **917 arêtes**, **7 lignes de bus** et **51 arrêts**.
   - **Degré du nœud 0** (`map.neighbors(0).length`) : **5**.

---

## 2. `settings` — les réglages

1. **Valeurs par défaut et chargement de `gros-bus`** :
   - Les valeurs par défaut vivent dans `src/main/resources/simulation.properties` (constante `Settings.DEFAULTS = "/simulation.properties"`).
   - Pas à pas pour `gros-bus` :
     1. `Main.main` appelle `ScenarioChooser.choose()` sur l'EDT.
     2. L'utilisateur choisit `"gros-bus"` et clique sur **Lancer** → `ScenarioChooser` appelle `Scenarios.load("gros-bus")`.
     3. `Scenarios.load` ouvre `/scenarios/gros-bus.properties` via `Resources.open(...)` et appelle `Settings.withOverrides(reader)`.
     4. `Settings.withOverrides` charge d'abord toutes les clés par défaut via `Settings.readDefaults()` (`/simulation.properties`), puis appelle `properties.load(reader)` qui écrase uniquement `fleet.busCapacity = 40`.
     5. `Settings.from(properties)` valide chaque clé via `Keys` (`integer`, `decimal`, `choice`) et construit le record immuable `Settings`.

2. **Ressources (`getResourceAsStream`) vs fichiers** :
   - Lire depuis le *classpath* via `Resources.open` (`Class.getResourceAsStream`) fonctionne quel que soit le répertoire courant de lancement (bouton Play d'IntelliJ, `mvn exec:java`, ou application empaquetée dans un `.jar`), alors qu'un chemin de fichier relatif casserait dès que le dossier de travail change ou dans un `.jar`.

3. **Expérience (`fleet.busCapacity = 0`)** :
   - Le démarrage échoue immédiatement avec `IllegalArgumentException: fleet.busCapacity = 0 : hors plage [1 .. 100]`.
   - C'est la classe **`settings.Keys`** (méthode `Keys.integer`, appelée par `Settings.from`, via `Keys.check`) qui la refuse.
   - **Pourquoi c'est mieux (*fail-fast*)** : échouer dès le chargement avec le nom exact de la clé fautive évite de lancer une simulation invalide qui provoquerait plus tard une division par zéro, des bus incapables d'embarquer qui que ce soit ou des métriques absurdes.

---

## 3. `graph` — Dijkstra générique

1. **Rôle de la `PriorityQueue` dans `ShortestPath.find`** :
   - La file de priorité extrait toujours en tête le sommet dont le coût cumulé depuis les sources est minimal (`(a, b) -> Double.compare(a.cost(), b.cost())`).
   - Chaque entrée est un `private record Entry<N>(N node, double cost)` contenant un nœud du graphe et le coût total du chemin découvert jusqu'à ce nœud au moment de l'insertion.

2. **Entrées périmées (*stale*)** :
   - Lorsqu'un chemin encore moins cher vers un même nœud est trouvé plus tard, on ajoute une nouvelle `Entry` plus petite dans la `PriorityQueue` sans retirer l'ancienne. Quand l'ancienne ressort, `head.cost() > cost.get(head.node())` est vrai et on l'ignore (`continue`).
   - **Pourquoi les ignorer plutôt que les retirer ?** `PriorityQueue.remove(Object)` en Java fait une recherche linéaire en $O(N)$, alors qu'insérer un doublon et l'ignorer à la sortie coûte seulement $O(\log E)$ (insertion/extraction dans le tas binaire).

3. **Les trois utilisations de `ShortestPath.find` dans le projet** :
   1. **`map/BusLinePlanner`** : trace chaque ligne de bus entre deux intersections éloignées. **Nœud** : `Integer` (identifiant d'intersection). **Coût d'un pas** : distance géométrique pondérée entre intersections (avec pénalité pour favoriser un bon étalement et éviter de réemprunter toujours les mêmes tronçons).
   2. **`trip/TripPlanner`** (via `BusNetwork`) : calcule le meilleur trajet en bus avec correspondances. **Nœud** : `BusNetwork.Boarding(int stop, int line)`. **Coût d'un pas** : nombre de minutes (tronçons + arrêt) entre arrêts consécutifs sur la même ligne, ou `transferMinutes` pour changer de ligne au même arrêt.
   3. **`trip/Roads`** (`dijkstraRoute`, avant remplacement par `bfsRoute` en Q14) : calcule la route la plus rapide pour les Uber. **Nœud** : `Integer` (identifiant de nœud routier). **Coût d'un pas** : `1.0` (1 minute simulée par tronçon).

4. **Complexité de `ShortestPath.find`** :
   - En fonction du nombre de nœuds $V$ et de pas (arêtes) $E$ : **$O((V + E) \log V)$** (ou $O((V + E) \log E)$ avec entrées périmées, qui équivaut à $O((V + E) \log V)$ puisque $E \le V^2 \Rightarrow \log E \le 2 \log V$) en temps, et **$O(V + E)$** en mémoire (`cost`, `previous` et `PriorityQueue`).

---

## 4. `trip` — les trajets

1. **`Boarding` et paire `(arrêt, ligne)`** :
   - `BusNetwork.Boarding(int stop, int line)` représente l'état « être à l'arrêt `stop` à bord (ou en attente) de la ligne `line` ».
   - Si un nœud était seulement un arrêt, Dijkstra ne saurait pas **de quelle ligne on arrive** et ne pourrait donc pas facturer le coût de correspondance (`transferMinutes`) uniquement lorsqu'on **change** de ligne.
   - **Exemple** : si la ligne A relie l'arrêt 1 → 2 → 3 en 8 min, et la ligne B relie 1 → 2 (3 min) puis la ligne A relie 2 → 3 (3 min) avec `transferMinutes = 5`, le chemin B+A coûte $3 + 5 + 3 = 11$ min contre $8$ min en restant sur A ; sans distinguer `(2, A)` et `(2, B)`, Dijkstra choisirait à tort le segment 1 → 2 de la ligne B.

2. **`TripPlanner.toRides(List<Boarding> path)`** :
   - Parcourt la suite de `Boarding` en mémorisant `rideStart = path.getFirst()`. Dès que `current.line() != previous.line()`, il émet un `new BusRide(previous.line(), rideStart.stop(), previous.stop())` regroupant tous les arrêts consécutifs sur la même ligne, puis réinitialise `rideStart = current`. À la fin de la boucle, il ajoute la dernière course jusqu'à `path.getLast().stop()`.

3. **Interface `sealed` `Ride`** :
   - `public sealed interface Ride permits BusRide, UberRide` restreint la hiérarchie exactement à deux implémentations connues du compilateur.
   - Le projet profite du **`switch` exhaustif sans `default`** dans `Snapshot.view(Customer)` (pour produire `CustomerView.Mode.BUS` ou `UBER`) et le compilateur garantit qu'un nouveau mode de transport ne peut pas être oublié dans les `switch`.

4. **Tarifs en cents (`long`) dans `Fares`** :
   - Les `double` en virgule flottante binaire (IEEE 754) ne représentent pas exactement les fractions décimales : par exemple `0.10 + 0.20 == 0.30000000000000004`, ou après 10 000 courses de 3,50 \$ + 0,60 \$/min, des erreurs d'arrondi s'accumulent dans les recettes. Stocker les montants en **cents dans un `long`** garantit une arithmétique entière exacte.

---

## 5. `agent` — les acteurs

1. **`Bus` arrivant à un terminus** :
   - Dans `Bus.update(long currentTick)` : quand `movement.step()` atteint le terminus, `index += direction` puis `map.isStop(...)` remet `dwellTicksLeft = Time.STOP_DWELL_TICKS`.
   - Pendant les ticks suivants, `dwellTicksLeft` décrémente jusqu'à 0 (pendant cet arrêt, `Bus.isHeadingTo(nodeId)` considère déjà le bus comme retourné grâce à `effectiveDirection = -direction`).
   - Une fois `dwellTicksLeft == 0`, `update` appelle `Bus.departToNextNode()` : comme `index + direction` sortirait de `[0, nodes.size() - 1]`, il inverse `direction = -direction` et lance `movement.headTo(nodes.get(index + direction))`.

2. **Machine à états de `Customer`** :

```
             tryToBoard() [Client, Bus]
          +-------------------------------+
          |                               v
    [WAITING] --- tryClaim() [Uber] --> [ASSIGNED] --- pickedUp() [Uber] --> [IN_TRANSIT]
       |  ^                                                                    |     |
       |  |                                    finishRide() [correspondance]   |     |
       |  +--------------------------------------------------------------------+     |
       |                                        (appelé par Client ou Uber)          |
       | tryGiveUpIfWaiting()                                                        | finishRide()
       | [Simulation, phase 4]                                                       | (dernière course)
       v                                                                             v
   [GAVE_UP]                                                                     [ARRIVED]
```

3. **Composition (`Movement`) plutôt qu'héritage (`Vehicle`)** :
   - `Bus` et `Uber` délèguent le déplacement sur un tronçon et l'interpolation (`x`, `y`, `previousX`, `previousY`, `headTo`, `step`) à un champ `private final Movement movement`.
   - **Apports** : évite de forcer un couplage rigide (un `Bus` suit une `BusLine` avec capacité variable et `AtomicInteger`, un `Uber` suit une route dynamique `Deque<Integer>` et erre au hasard), facilite le test isolé de `Movement` (`MovementTest`) et évite le problème de classe de base fragile. Avec l'héritage, modifier la classe mère risquerait d'impacter les deux agents et exposerait des champs `protected` difficiles à raisonner.

4. **Boucle CAS de `Bus.tryBoard()`** :
   - `Bus.tryBoard()` lit `int seated = passengers.get()`, retourne `false` si `seated >= capacity`, sinon tente `passengers.compareAndSet(seated, seated + 1)` et recommence en boucle si un autre thread a modifié `passengers` entre-temps.
   - **Scénario d'erreur avec `if (passengers < capacity) passengers++;`** (capacité = 5, `passengers = 4`) :
     1. Thread A lit `passengers == 4 < 5` (vrai).
     2. Thread B lit `passengers == 4 < 5` (vrai).
     3. Thread A incrémente à `5` et monte.
     4. Thread B incrémente à `6` et monte aussi → le bus dépasse sa capacité (6/5) !

5. **Même scénario pour `Customer.tryClaim()` et deux Uber** :
   - `Customer.tryClaim()` vérifie `UberRide` puis exécute `state.compareAndSet(State.WAITING, State.ASSIGNED)`.
   - Avec `if (state == WAITING) { state = ASSIGNED; return true; }`, deux Uber sur deux threads peuvent lire `WAITING` simultanément, passer tous les deux à `ASSIGNED` et renvoyer `true` : deux voitures partiraient chercher le même client. Le `compareAndSet` garantit qu'un seul Uber réussit la transition.

6. **Rôle de `VehicleView` et `CustomerView`** :
   - Ce sont des `record` **immuables** capturant une photo cohérente d'un agent à la fin d'un tick (`Snapshot.capture`).
   - L'interface (EDT Swing) ne lit jamais directement les `Bus` ou `Customer` car ceux-ci sont mutés en continu sur le thread du moteur et les threads de travail : lire un `Bus` en cours de déplacement pourrait afficher une coordonnée `x` du tick $t$ avec une coordonnée `y` du tick $t+1$ (*tearing*) ou déclencher une `ConcurrentModificationException` sur les listes.

---

## 6. `metrics` — les compteurs

1. **Pourquoi `compteur++` perd des mises à jour** :
   - `compteur++` n'est pas atomique : il se décompose en **3 étapes** : (1) lecture de la valeur en mémoire vers un registre (`READ`), (2) addition `+ 1` (`MODIFY`), (3) écriture en mémoire (`WRITE`).
   - Si Thread 1 et Thread 2 lisent tous deux `10`, chacun calcule `11` et écrit `11` : deux incréments ont eu lieu, mais le compteur n'a augmenté que de 1 (une mise à jour perdue).

2. **`LongAdder` vs `AtomicLong`** :
   - **`LongAdder`** répartit la contention sur plusieurs cellules internes (une par thread en cas de conflit) et ne fait la somme (`sum()`) que lors de la lecture rare (une fois par tick dans `Snapshot.capture`).
   - **`AtomicLong`** serait meilleur lorsqu'on a besoin d'une valeur exacte à chaque instant, d'opérations atomiques composées comme `accumulateAndGet(x, Math::max)` (comme en Q1 : impossible avec `LongAdder` qui ne sait faire que des additions) ou lorsqu'il y a très peu de contention en écriture et beaucoup de lectures.

3. **Expérience (`MetricsRaceTest` et `BoardingRaceTest`)** :
   - Avec `LongAdder` (code d'origine) : `MetricsRaceTest` passe systématiquement (`delivered == 800_000` sur 8 threads × 100 000).
   - En remplaçant `delivered` par un simple `long` non synchronisé (`delivered++`), `MetricsRaceTest` échoue systématiquement avec un total bien inférieur à `800_000` (souvent entre ~150 000 et ~500 000), démontrant les mises à jour perdues sous contention. (Code rétabli en `LongAdder` ensuite.)

---

## 7. `engine` — le moteur

1. **Les 4 phases de `Simulation.tick()`** :
   1. **Bus** (séquentielle) : chaque bus avance (`bus.update(tick)`), puis `busStops.refresh(buses)` reconstruit l'index des bus arrêtés. Très peu d'objets et sans contention : inutile de paralléliser.
   2. **Uber** (**parallèle**, sauf le `Dispatcher` Q12 qui tourne juste avant sur le thread moteur) : `uberRequests.refresh(customers)`, puis chaque Uber avance et réserve un client. Parallélisable car les réservations passent par `Customer.tryClaim()` (CAS).
   3. **Clients** (**parallèle**, en deux barrières : `getOffIfArrived` puis `boardIfPossible`) : c'est la population la plus nombreuse ; la séparation en deux temps garantit que les places libérées par les descentes sont immédiatement disponibles pour les montées du même tick, protégées par `Bus.tryBoard()` et `Metrics`.
   4. **Bilan** (séquentielle sur le thread moteur) : expiration de patience (`expireDueCustomers`), vidage du journal (`eventLog.drain()`), suppression des clients `ARRIVED`, génération de nouveaux clients (`spawner.nextTrips()`), publication du `Snapshot`. Doit être séquentielle car elle modifie la liste `customers` et la `PriorityQueue` non thread-safe.

2. **Rythme fixe de `Simulation.run()` et `MAX_LAG_NANOS`** :
   - Maintient une échéance cumulée `nextTick += tickPeriodNanos()` (où `tickPeriodNanos = 1_000_000_000L / (ticksPerSecond * speed)`), puis attend le temps restant via `LockSupport.parkNanos(wait)`.
   - Si le moteur a pris plus de `MAX_LAG_NANOS` (250 ms) de retard (`-wait > MAX_LAG_NANOS`), il réinitialise `nextTick = System.nanoTime()` pour abandonner l'arriéré au lieu d'enchaîner frénétiquement des centaines de ticks d'un coup (*spiral of death*).

3. **Mesure du « rythme du moteur »** :
   - Dans `DashboardPanel.refresh()`, chaque fois qu'une seconde réelle s'est écoulée (`now - lastMeasureNanos >= 1_000_000_000L`), on calcule `measuredTicksPerSecond = (snapshot.tick() - lastTick) * 1e9 / (now - lastMeasureNanos)`, comparé à la cible `ticksPerSecond * speed`.
   - Un rythme durablement sous la cible signifie que le temps de calcul d'un tick dépasse `tickPeriodNanos()` : le CPU n'arrive plus à tenir la cadence demandée (ex. en ×16 sur une très grosse ville).

4. **Expérience (threads actifs dans `Customer.update` / `boardIfPossible`)** :
   - En exécution, on observe : le thread `main` (terminé après lancement), `AWT-EventQueue-0` (EDT Swing pour l'interface), `simulation-engine` (le thread démon du moteur), et les threads travailleurs du pool (`ForkJoinPool.commonPool-worker-*` avant Q13, puis `sim-worker-1..N` après Q13).
   - Ce sont les threads travailleurs (`sim-worker-*`) qui exécutent `boardIfPossible` / `getOffIfArrived` (et `simulation-engine` lui-même lorsque `workerThreads == 1`).

5. **Tableau des structures partagées** :

| Donnée partagée | Threads qui écrivent | Threads qui lisent | Mécanisme de sûreté |
| --- | --- | --- | --- |
| `Bus.passengers` | Travailleurs clients (`tryBoard`, `alight`) | Travailleurs clients, moteur (`Snapshot.capture`) | `AtomicInteger` (CAS + `decrementAndGet`) |
| `Customer.state` | Travailleurs Uber (`tryClaim`, `pickedUp`, `droppedOff`), travailleurs clients (`tryToBoard`, `finishRide`), moteur (`tryGiveUpIfWaiting`) | Moteur (`uberRequests`, `Snapshot`, phase 4), travailleurs | `AtomicReference<State>` (`compareAndSet` / `set` / `get`) |
| Compteurs `Metrics` (`delivered`, `longestWaitTicks`, …) | Travailleurs clients et Uber | Moteur (`Snapshot.capture`) | `LongAdder` (sommes) et `AtomicLong` (`accumulateAndGet`, Q1) |
| `Simulation.snapshot` | Moteur (`publishSnapshot`) | EDT Swing (`SimulationPanel`, `DashboardPanel`) | Référence `volatile` + objet `Snapshot` profondément immuable |
| `Simulation.speed`, `paused`, `CustomerSpawner.rushHour` | EDT Swing (boutons du tableau de bord) | Moteur (`Simulation.run`, `spawner.nextTrips`) | Champs `volatile` |

6. **Pourquoi `volatile Snapshot` sans verrou suffit** :
   - L'écriture sur un champ `volatile` établit une relation ***happens-before*** avec toute lecture ultérieure de ce champ : l'EDT est garanti de voir la dernière référence publiée et tous les champs déjà construits de l'objet. Comme `Snapshot` (et ses `List.copyOf` / `Map.copyOf` / `record`) est **immuable**, aucun thread ne le modifie après publication.
   - Sans `volatile`, l'EDT pourrait lire indéfiniment une référence mise en cache dans un registre CPU (interface figée) ou observer un objet partiellement initialisé. Si `Snapshot` était modifiable, le moteur pourrait écraser ses listes pendant que Swing les parcourt (`ConcurrentModificationException` ou données incohérentes).

---

## 8. `ui` — l'interface

1. **Image en cache dans `MapRenderer`** :
   - La carte statique (routes, lignes, arrêts, zone BFS) est rendue **une seule fois** dans un `BufferedImage` (`SimulationPanel.mapImage`), régénéré uniquement si la fenêtre change de taille.
   - Redessiner ~1 000 tronçons antialiasés + lignes + arrêts + textes 60 fois par seconde consommerait inutilement du temps CPU/GPU sur l'EDT et ferait chuter la fluidité de l'interface.

2. **Interpolation fluide (`alpha`) dans `SimulationPanel`** :
   - Dans `SimulationPanel.drawVehicles`, on calcule :
     `double alpha = Math.clamp((double) (System.nanoTime() - snapshot.publishedAtNanos()) / snapshot.tickPeriodNanos(), 0.0, 1.0);`
   - Chaque véhicule est ensuite dessiné à `x = previousX + (x - previousX) * alpha` (et idem pour `y`), ce qui produit une animation fluide à 60 FPS entre deux ticks calculés à 20 ticks/s.

3. **Appels à `DashboardPanel.refresh()`** :
   - Appelé par le `javax.swing.Timer` créé dans `MainWindow` (`new Timer(FRAME_MILLIS, ...)` avec `FRAME_MILLIS = 16` ms), donc sur l'**EDT** (*Event Dispatch Thread*), environ **60 fois par seconde** (~62,5 Hz).

4. **Chemin complet d'une nouvelle statistique** :
   1. **`Metrics`** (thread travailleurs / moteur) : mise à jour atomique (`LongAdder` ou `AtomicLong`) + accesseur.
   2. **`Snapshot.capture`** (thread moteur, fin de phase 4) : lit `metrics.<stat>()` et la copie dans le `record Snapshot.Stats`.
   3. **`Simulation.publishSnapshot`** : publie la nouvelle instance dans `private volatile Snapshot snapshot`.
   4. **`StudentPanel.refresh(Snapshot)`** (EDT Swing, appelé par `DashboardPanel.refresh()`) : lit `snapshot.stats().<stat>()` et ajoute la ligne formatée à la boîte « Vos fonctionnalités ».

---

## 9. `map` — la génération et SQLite

1. **Échantillonnage de Poisson (`RoadLayout.sampleIntersections`)** :
   - Lance jusqu'à `SAMPLING_ATTEMPTS` (30 000) points aléatoires dans la zone intérieure `[MARGIN, width - MARGIN] × [MARGIN, height - MARGIN]` et n'accepte un point candidat que si sa distance à **tous** les points déjà retenus est `>= city.intersectionSpacing()`.
   - Cette contrainte de distance minimale empêche mathématiquement deux intersections d'être trop proches, éliminant les amas.

2. **Graphe de Gabriel (`RoadLayout.gabrielGraph`) et tests de `MapGeneratorTest`** :
   - **Règle** : deux intersections $i$ et $j$ sont reliées par une route si et seulement si **aucune autre intersection** ne se trouve strictement à l'intérieur du cercle de diamètre $[i, j]$.
   - **`graphIsConnected`** : lance un parcours en largeur (`reachableFrom`) depuis le nœud `0` et vérifie que le nombre de nœuds atteints égale `map.nodeCount()`.
   - **`roadsNeverCrossOutsideIntersections`** : teste chaque paire d'arêtes ne partageant pas d'extrémité avec un test d'orientation par produit vectoriel (`properlyIntersect` / `cross`) pour vérifier qu'aucun couple de segments ne se croise.

3. **Régénération de `transit.db` et empreinte (`meta`)** :
   - `MapStore.loadOrGenerate` calcule une empreinte `fingerprint = "v" + SCHEMA_VERSION + " seed=" + seed + " " + city` et la compare à la valeur stockée dans la table `meta` (`key = 'fingerprint'`).
   - `transit.db` n'est régénéré que si le fichier n'existe pas encore, si la table `meta` est absente, ou si l'empreinte diffère (changement de `SCHEMA_VERSION`, `seed` ou de n'importe quel champ de `Settings.City`, incluant `city.roadLayout` ajouté en Q15).

4. **Aucun accès SQLite pendant la simulation** :
   - Les accès disque (I/O SQLite) sont des ordres de grandeur plus lents que la RAM (millisecondes vs nanosecondes) et introduiraient des blocages imprévisibles dans la boucle temps réel du moteur (20 à 320 ticks/s). SQLite est donc cantonné au démarrage à froid (`MapStore`, `CityReport`) et aux actions ponctuelles à froid (`RunLog.save` sur clic).

---

## 10. Questions transversales

1. **Graphe des dépendances entre les 9 paquetages** :

```
        ui  ---------> engine, model, trip, map, metrics, settings
         |                |
         v                v
      (Main)         engine ----> agent, metrics, model, settings, trip
                          |
                          +--> agent ----> metrics, model, trip
                                 |
                                 +--> trip ----> graph, model
                                 +--> map  ----> graph, model, settings
                                 +--> metrics -> model  (note : RunLog Q4 lit Snapshot)
                                 +--> graph, model, settings (feuilles indépendantes)
```

   - **Pourquoi aucune flèche ne remonte vers `ui` ?** Cela découple totalement la logique métier (moteur, agents, graphes, persistance) de l'affichage Swing : on peut exécuter et tester tout le moteur en mode *headless* (`mvn test`, benchmarks, simulations rapides) sans ouvrir de fenêtre ni dépendre de l'EDT, et on pourrait remplacer Swing par une autre interface sans toucher au moteur.

2. **Évaluation Clean Code d'une classe facile à lire vs difficile à lire** :
   - **Très bien écrite : `trip/Fares.java` (ou `graph/ShortestPath.java`)** — courte (< 85 lignes), une seule responsabilité claire, immuable, aucune constante magique, noms du domaine (`busTripCents`, `uberRideCents`), javadoc précise.
   - **Plus difficile à lire : `engine/Simulation.java`** — classe la plus longue du projet (> 250 lignes) qui cumule le cycle de vie du thread (`run`, `LockSupport`), l'ordonnancement des 4 phases, la parallélisation (`ExecutorService`), la patience (`PriorityQueue`), le journal d'événements et le dispatch ; elle gagnerait à déléguer la boucle d'horloge ou la patience à une classe dédiée pour revenir sous les ~150 lignes recommandées par `ETUDIANTS.md`.

3. **Ajouter un 3ᵉ mode de transport (vélo en libre-service)** :
   - **`trip`** : créer `record BikeRide(int from, int to) implements Ride` et l'ajouter à la clause `permits` de `Ride` (le compilateur signalera immédiatement tous les `switch` à mettre à jour), plus une méthode de tarification dans `Fares` et la planification dans `TripPlanner`.
   - **`settings`** : ajouter les clés de flotte/tarif vélo dans `simulation.properties` et `Settings`.
   - **`agent`** : créer `BikeStation` (capacité de vélos disponibles avec `AtomicInteger` comme `Bus`), adapter `Customer` pour emprunter/rendre un vélo, et ajouter `CustomerView.Mode.BIKE` / `VehicleView.Kind.BIKE`.
   - **`engine`** : instancier les stations dans `Simulation`, générer des trajets vélo dans `CustomerSpawner`, ajouter les compteurs dans `Metrics` et `Snapshot`.
   - **`ui`** : ajouter les couleurs dans `Palette` et le rendu dans `MapRenderer` / `VehicleRenderer` / `FaresSection`.
