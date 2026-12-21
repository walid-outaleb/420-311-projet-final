# Réponses écrites — Questions de développement (Partie C — 15/15)

Ce document rassemble les justifications techniques, analyses de complexité, comparaisons d'alternatives et mesures pour **Q1, Q2, Q3, Q4, Q6, Q7, Q8, Q9, Q11, Q12, Q13 et Q15**.
Les questions **Q5, Q10 et Q14** (réalisées par Akli Tamani) sont documentées dans [`REPONSES_Q5_Q10_Q14.md`](REPONSES_Q5_Q10_Q14.md).

## Répartition de l'équipe (15/15 — plafond 100 %)

| Niveau | Questions | Auteur(s) |
| --- | --- | --- |
| ★ | Q1, Q2, Q3, Q4, Q5 | Q1 : Nathanaël (finalisé/intégré par Walid) · Q2, Q3, Q4 : **Walid Outaleb** · Q5 : Akli Tamani |
| ★★ | Q6, Q7, Q8, Q9, Q10 | Q6, Q7, Q9 : **Walid Outaleb** · Q8 : Nathanaël (finalisé/corrigé par Walid) · Q10 : Akli Tamani |
| ★★★ | Q11, Q12, Q13, Q14, Q15 | Q11 : Nathanaël (refactoré `EventLog` + intégré par Walid) · Q12, Q13, Q15 : **Walid Outaleb** · Q14 : Akli Tamani |

---

## Niveau ★

### Q1. La plus longue attente (`AtomicLong`)
- **Auteurs** : Nathanaël Jules Mugara (base) & Walid Outaleb (intégration `recordBoarding`, `Snapshot`, `StudentPanel`, test concurrentiel).
- **Où** : `metrics/Metrics.java` (`// FAIT Q1`), `engine/Snapshot.java`, `ui/StudentPanel.java`, test `ConcurrencyAndPatienceRegressionTest.longestWaitNeverLosesTheMaximumUnderConcurrentLoad`.
- **Mécanisme & course critique** : Avec un simple `long` et `if (wait > record) record = wait`, Thread A (wait = 500) et Thread B (wait = 200) peuvent tous deux lire `record == 100`, entrer dans le `if`, puis A écrit 500 et B écrit 200 en dernier : le vrai maximum 500 est perdu. `AtomicLong.accumulateAndGet(waitTicks, Math::max)` exécute en interne une boucle **CAS** (*compare-and-set*, même principe que `Bus.tryBoard`) : il lit la valeur courante `prev`, calcule `next = Math.max(prev, waitTicks)` et tente `compareAndSet(prev, next)`, en recommençant tant qu'un autre thread a modifié la valeur.
- **Alternative comparée (`LongAdder` / `synchronized`)** : `LongAdder` ne convient **pas** pour un maximum car il accumule des sommes indépendantes par cellule et ne supporte que l'addition (pas d'opération idempotente de type `max` sans synchronisation externe). `synchronized` fonctionnerait mais bloquerait les threads et est interdit par la consigne.
- **Complexité** : $O(1)$ amorti en temps (pas de verrou), $O(1)$ en mémoire (un seul `AtomicLong`).

### Q2. Les clients en attente par ligne (`HashMap`)
- **Auteur** : Walid Outaleb.
- **Où** : `engine/Snapshot.java` (`// FAIT Q2`), `ui/StudentPanel.java`.
- **Structure & mécanisme** : Lors du parcours unique des clients dans `Snapshot.capture` (sur le thread moteur), chaque client en attente d'un bus (`CustomerView.Mode.BUS`) incrémente son compteur via `waitingByLine.merge(cv.line(), 1, Integer::sum)` dans une `HashMap<Integer, Integer>`, puis la table est figée avec `Map.copyOf(...)`. `StudentPanel` affiche les entrées triées par numéro de ligne (les lignes sans client en attente sont omises, et un message clair s'affiche si aucune file bus n'existe).
- **Complexité & alternative (`TreeMap`)** : Le comptage avec `HashMap` coûte **$O(C)$** en temps moyen ($O(1)$ par client) et **$O(L)$** en mémoire ($L$ = nombre de lignes, 7 par défaut). Utiliser directement une **`TreeMap<Integer, Integer>`** donnerait un affichage déjà trié sans tri côté interface, au coût de **$O(C \log L)$** (insertion/recherche en $O(\log L)$ dans un arbre rouge-noir) — négligeable pour $L=7$, mais `HashMap` + tri des $L$ clés à l'affichage ($O(C + L \log L)$) reste asymptotiquement optimal quand $C \gg L$.

### Q3. Le taux d'occupation des bus (parcours de `List`, agrégation)
- **Auteur** : Walid Outaleb.
- **Où** : `engine/Snapshot.java` (`// FAIT Q3`), `ui/StudentPanel.java`.
- **Mécanisme** : Un seul parcours de `vehicles` dans `Snapshot.capture` (en ignorant les Uber) cumule `totalBusPassengers`, `totalBusCapacity`, le nombre de bus `FULL` et identifie le bus le plus chargé (`id (passagers/capacité)`). Le taux est calculé en virgule flottante `(double) totalBusPassengers / totalBusCapacity` (0,0 si aucun bus).
- **Pourquoi sur le thread moteur et pas dans l'interface ?** L'EDT Swing ne doit faire que du rendu léger et afficher un état déjà agrégé dans le `Snapshot` immuable, évitant de recalculer la statistique 60 fois par seconde alors que les données ne changent qu'au rythme des ticks.
- **Somme ÷ somme vs moyenne des taux** : Si tous les bus ont la même capacité, les deux calculs coïncident ; dès que les capacités diffèrent (ex. un bus de 40 places plein à 40/40 et un minibus de 5 places vide à 0/5), la moyenne des taux donne 50 % alors que le taux réel d'occupation de la flotte est $40/45 \approx 88,9\%$ ! La formule pondérée $\sum \text{passagers} / \sum \text{places}$ est donc la seule mesure exacte.
- **Complexité** : $O(V)$ en temps (un seul passage sur les véhicules), $O(1)$ en mémoire.

### Q4. Enregistrer la séance en SQLite (`JDBC`, `PreparedStatement`)
- **Auteur** : Walid Outaleb.
- **Où** : `metrics/RunLog.java`, `ui/DashboardPanel.java` (`// FAIT Q4`), `engine/Simulation.seed()`, test `metrics/RunLogTest.java`.
- **Mécanisme** : Le bouton « Enregistrer la séance » lit la référence `volatile Snapshot` (sans bloquer le moteur) et appelle `RunLog.save(Path.of("transit.db"), simulation.seed(), snap)` qui exécute `CREATE TABLE IF NOT EXISTS run_stats (...)` puis insère une ligne via `PreparedStatement` dans un bloc `try`-with-resources. `MapStore.save` ne supprime jamais `run_stats`.
- **Pourquoi sur un clic plutôt qu'à chaque tick ?** Chaque écriture SQLite implique un accès disque (`fsync`) coûtant plusieurs millisecondes ; à 20–320 ticks/s, écrire à chaque tick effondrerait le moteur et ferait grossir la base inutilement.
- **Alternative comparée (`PreparedStatement` vs concaténation `+`)** : Concaténer des chaînes SQL expose aux **injections SQL** et plante dès qu'une valeur contient une apostrophe (`'`). `PreparedStatement` sépare le code SQL des données liées (`setString`, `setLong`, `setDouble`), échappe proprement les paramètres et permet au moteur SQL de réutiliser le plan de requête.
- **Complexité** : $O(1)$ (une insertion par clic), $O(1)$ en mémoire.

---

## Niveau ★★

### Q6. Premier arrivé, premier servi (`ArrayDeque`)
- **Auteur** : Walid Outaleb.
- **Où** : `agent/UberRequests.java` (`// FAIT Q6`), `agent/Uber.java`, `settings/Settings.java`, `settings/Keys.java`, `simulation.properties`, test `agent/UberFifoDispatchTest.java`.
- **Structure & mécanisme** : Clé `fleet.uberDispatch = nearest | fifo | dispatcher` (défaut `nearest`). À chaque tick (sur le thread moteur), `UberRequests.refresh` reconstruit une `ArrayDeque<Customer>` ordonnée par `waitingSince()` croissant (puis `id()`), en ajoutant chaque demande par `addLast`. Reconstruire à chaque tick évite de maintenir des suppressions coûteuses de clients réservés ou ayant abandonné entre deux ticks. Pendant la phase parallèle des Uber, chacun parcourt la file dans l'ordre FIFO en lecture seule et appelle `Customer.tryClaim()` pour trancher les accès concurrents sans verrou.
- **Complexité** :
  - `nearest` : $O(C \log C)$ par Uber libre (tri de toutes les demandes par distance) → $O(U \cdot C \log C)$ par tick.
  - `fifo` : $O(C \log C)$ une seule fois dans `refresh`, puis **$O(1)$ amorti** par Uber libre (essaie la tête de file jusqu'au premier `tryClaim()` réussi), et $O(C)$ en mémoire.
- **Mesure sur `flotte-uber` (10 h simulées = 6 000 ticks)** :

| Stratégie (`fleet.uberDispatch`) | Attente moyenne | Plus longue attente | File Uber à 16 h | Clients livrés |
| --- | --- | --- | --- | --- |
| `nearest` (défaut) | 51,9 min | 511,7 min | 143 | 221 |
| `fifo` (Q6) | 48,6 min | **443,1 min** | 177 | 185 |

  En FIFO, l'**équité** s'améliore nettement (record d'attente réduit de **−68,6 min**), mais les Uber parcourent davantage de distance à vide pour chercher le client le plus ancien à l'autre bout de la ville, ce qui réduit le débit (185 livrés vs 221) et allonge la file verte.

### Q7. Mémoriser les itinéraires (`HashMap` de mémoïsation)
- **Auteur** : Walid Outaleb.
- **Où** : `trip/TripPlanner.java` (`// FAIT Q7`), test `trip/TripPlannerCacheTest.java`.
- **Structure & mécanisme** : Clé immuable `private record StopPair(int origin, int destination)` (bénéficiant automatiquement de `equals`/`hashCode` par valeur, contrairement à un `int[]` qui compare par référence) associée à une `HashMap<StopPair, List<BusRide>>`. `planByBus` utilise `cache.computeIfAbsent(new StopPair(origin, destination), this::computeByBus)` et renvoie une `List.copyOf(rides)` immuable.
- **Taille & mémoire** : La ville par défaut compte **51 arrêts**, donc au maximum $51 \times 50 = \mathbf{2\,550}$ paires distinctes. Chaque entrée occupe ~150–200 octets (clé + nœud `HashMap` + petite liste de 1–3 `BusRide`), soit **moins de 500 Ko** au total.
- **Thread-safety & alternative** : `planByBus` n'est appelé que par `CustomerSpawner.nextTrips()` en phase 4 de `Simulation.tick()`, donc exclusivement sur le **thread unique du moteur**. Une simple `HashMap` suffit donc sans surcoût ; si plusieurs threads devaient un jour planifier des trajets en parallèle, on la remplacerait par une **`ConcurrentHashMap`** (au coût d'un léger surcoût de synchronisation).
- **Mesure (10 000 appels `planByBus` aléatoires sur la ville par défaut)** :
  - Sans cache (estimation à 6,3 µs/Dijkstra) : **≈ 63,5 ms**.
  - Avec cache à froid (10 000 appels, dont 2 497 *cache misses* Dijkstra) : **16,36 ms** (**×3,9** plus rapide).
  - Avec cache chaud (10 000 appels suivants, 0 Dijkstra) : **0,51 ms** (**×124** plus rapide !).
- **Complexité** : $O(1)$ amorti sur *cache hit* (contre $O((V + E) \log V)$ pour Dijkstra), $O(S^2)$ en mémoire ($S$ = nombre d'arrêts).

### Q8. Les clients qui abandonnent (`PriorityQueue` par échéance)
- **Auteurs** : Nathanaël Jules Mugara (base) & Walid Outaleb (clé `customers.patienceMinutes`, conversion `Time.TICKS_PER_SIM_MINUTE`, `Snapshot`, `StudentPanel`, test de non-régression).
- **Où** : `engine/Simulation.java` (`// FAIT Q8`), `engine/PatienceEntry.java`, `agent/Customer.java`, `metrics/Metrics.java`, `settings/Settings.java`, `simulation.properties`, `ui/StudentPanel.java`.
- **Structure & mécanisme** : À l'apparition d'un client, on insère `new PatienceEntry(spawnTick + patienceTicks, customer)` dans une `PriorityQueue` triée par `deadTick` croissant. En phase 4, `expireDueCustomers(tick)` regarde uniquement `patienceQueue.peek()` : tant que l'échéance est dépassée, il fait `poll()` et appelle `customer.tryGiveUpIfWaiting()` (`state.compareAndSet(WAITING, GAVE_UP)`).
- **Client déjà monté ou réservé** : Au lieu d'appeler `PriorityQueue.remove(obj)` (qui coûte $O(n)$), on laisse l'entrée dans la file (*lazy deletion*) : quand son échéance arrive, `tryGiveUpIfWaiting()` échoue atomiquement en $O(1)$ car l'état n'est plus `WAITING` (il est `ASSIGNED`, `IN_TRANSIT` ou `ARRIVED`), évitant toute course critique avec `Uber.tryClaim()`.
- **Complexité & alternative** : Par tick, si $k$ clients arrivent à échéance parmi $n$ entrées, le coût est **$O(1 + k \log n)$** (souvent $O(1)$ quand personne n'expire : un seul `peek()`), contre **$O(n)$** systématique à chaque tick pour un parcours complet de la liste des clients. Mémoire : $O(n)$.

### Q9. Interroger la ville en SQL (`JOIN`, `GROUP BY`, `ORDER BY`, `LIMIT`)
- **Auteur** : Walid Outaleb.
- **Où** : `map/CityReport.java`, `Main.java` (`// FAIT Q9`), `ui/MainWindow.java`, `ui/DashboardPanel.java`, `ui/StudentPanel.java`, test `map/CityReportTest.java`.
- **Mécanisme** : Exécute au démarrage deux requêtes SQL sur `transit.db` dans un bloc `try`-with-resources et stocke les résultats dans les records `LineStops(int line, int stops)` et `LineLength(int line, int nodes)` :
  1. `JOIN` entre `bus_line_nodes` et `nodes` sur `n.id = bln.node` filtré sur `WHERE n.type = 'INTERSECTION'`, groupé par `bln.line` (`GROUP BY`) et trié par `stops DESC`.
  2. `COUNT(*)` sur `bus_line_nodes` groupé par `line`, trié `DESC LIMIT 1`.
- **Pourquoi `JOIN` et `GROUP BY` ?** La table `bus_line_nodes` ne stocke que les identifiants de nœuds `(line, seq, node)` sans savoir si un nœud est une `INTERSECTION` (un arrêt) ou un `ROAD_POINT` : la jointure avec `nodes` est indispensable pour filtrer les arrêts. `GROUP BY` agrège les lignes par numéro de ligne pour calculer `COUNT(*)`.
- **Pourquoi en SQL plutôt qu'en Java ?** Le moteur SQLite fait le filtrage, l'agrégation et le tri directement au plus près des données (en utilisant les index des clés primaires), sans charger des tables entières en mémoire Java ni écrire de boucles manuelles ; le code est déclaratif, concis et vérifiable dans n'importe quel outil SQL.
- **Résultat mesuré sur la ville par défaut** : `L91(11), L22(10), L63(10), L25(9), L29(9), L14(8), L62(8) — plus longue : L91 (52 nœuds)`.
- **Complexité** : $O(M \log M)$ en temps côté SQLite ($M$ = lignes de `bus_line_nodes`, ~300 lignes), $O(L)$ en mémoire Java.

---

## Niveau ★★★

### Q11. Le journal des événements (`ConcurrentLinkedQueue`, producteurs / consommateur)
- **Auteurs** : Nathanaël Jules Mugara (base) & Walid Outaleb (classes `Event` et `EventLog`, publication depuis `Customer` via `BiConsumer` sans cycle de dépendance, `Snapshot`, `StudentPanel`, test de concurrence).
- **Où** : `engine/Event.java`, `engine/EventLog.java`, `engine/Simulation.java` (`// FAIT Q11`), `agent/Customer.java`, `engine/Snapshot.java`, `ui/StudentPanel.java`, test `ConcurrencyAndPatienceRegressionTest.eventLogLosesNoEventsUnderConcurrentPublishAndKeepsLastTen`.
- **Mécanisme** : Les clients (producteurs multiples sur plusieurs threads) appellent `eventLog.publish(new Event(tick, text))` qui fait `pending.offer(event)` dans une `ConcurrentLinkedQueue<Event>` sans blocage (*lock-free*). En phase 4, le thread unique du moteur (consommateur unique) appelle `eventLog.drain()` qui boucle sur `pending.poll() != null` (sans utiliser `size()` qui est en $O(n)$ et instable) et insère chaque événement en tête (`addFirst`) d'une `ArrayDeque<Event>` bornée à 10 (`removeLast` au-delà).
- **Pourquoi l'`ArrayDeque` peut rester non thread-safe ?** Parce qu'elle n'est **jamais** touchée par les threads clients : seul le thread moteur la lit et la modifie dans `drain()`, puis en publie une copie immuable (`List.copyOf`) dans le `Snapshot`.
- **Alternative comparée (`ArrayList` non synchronisée)** : Remplacer la `ConcurrentLinkedQueue` par une `ArrayList` sous plusieurs threads en ×16 provoque des **pertes d'événements**, des éléments `null`, voire une `ArrayIndexOutOfBoundsException` lors d'un redimensionnement concurrent du tableau interne, car `ArrayList.add` n'est pas atomique.
- **Complexité** : $O(1)$ par publication (`offer`) et $O(k)$ par tick pour drainer $k$ nouveaux événements ; $O(10) = O(1)$ en mémoire pour l'historique conservé.

### Q12. Un dispatcher central (`PriorityQueue` de paires Uber-client)
- **Auteur** : Walid Outaleb.
- **Où** : `engine/Dispatcher.java`, `engine/Simulation.java` (`// FAIT Q12`), `agent/Uber.java` (`assign`, `targetNode`), test `engine/DispatcherTest.java`.
- **Structure & mécanisme** : Activé par `fleet.uberDispatch = dispatcher`. Sur le thread moteur, avant la conduite des Uber, `Dispatcher.dispatch` construit les paires `(Uber libre, client en attente, distance)` dans une `PriorityQueue<Pairing>` triée par distance croissante (plafonnée aux `MAX_CANDIDATES_PER_UBER = 25` plus proches par Uber pour éviter une explosion en stress-test). Il dépile les paires gloutonnement à l'aide de deux `HashSet` (`assignedUbers`, `assignedCustomers`) et appelle `uber.assign(customer)`.
- **Exemple où le global bat l'individuel (2 Uber, 2 clients)** : Sur un axe, U1 est en $x=40$, U2 en $x=50$, C1 en $x=0$ et C2 en $x=50$. En individuel (`nearest`), si U1 agit avant U2, U1 choisit C2 (dist 10) et force U2 à aller en $x=0$ chercher C1 (dist 50) → **total = 60**. Le dispatcher central attribue d'abord la plus courte paire globale `(U2, C2)` (dist 0), puis `(U1, C1)` (dist 40) → **total = 40** (gain de 33 % !).
- **Résultat mesuré sur `flotte-uber` (10 h simulées)** : File verte réduite à **135** (vs 143 en `nearest` et 177 en `fifo`), plus longue attente abaissée à **401,1 min** (vs 511,7 min) et trajet porte-à-porte réduit à **115,5 min** (vs 117,1 min).
- **Deux Uber peuvent-ils viser le même client ? `tryClaim()` reste-t-il nécessaire ?** Avec le dispatcher seul sur le thread moteur, deux Uber ne peuvent plus viser le même client. `tryClaim()` reste toutefois **utile** : (1) pour garder les stratégies `nearest` et `fifo` fonctionnelles et thread-safe, et (2) par défense en profondeur pour garantir une transition d'état atomique `WAITING → ASSIGNED` (notamment vis-à-vis de `GAVE_UP`).
- **Complexité** : Avec $U$ Uber libres et $K = \min(C, 25)$ candidats par Uber, construction + dépilement en **$O(U \cdot K \log(U \cdot K))$** temps (ou $O(U \cdot C \log(U \cdot C))$ sans plafond) et $O(U \cdot K)$ mémoire.

### Q13. Remplacer `parallelStream` (`ExecutorService`, `invokeAll`)
- **Auteur** : Walid Outaleb.
- **Où** : `engine/Simulation.java` (`// FAIT Q13`), `settings/Settings.java`, `simulation.properties`, test `engine/ExecutorServiceTest.java`.
- **Mécanisme** : Crée un seul pool fixe `Executors.newFixedThreadPool(workerThreads, ...)` (threads démons nommés `sim-worker-*`, configuré par `engine.workerThreads` `[1 .. 32]`, fermé dans `Simulation.close()` et dans le `finally` de `run()`). La méthode `runInParallel` découpe la liste en au plus `N` tranches contiguës (`List.subList`), les soumet via `workers.invokeAll(tasks)` et vérifie chaque `Future.get()`.
- **Garantie *happens-before*** : Selon le *Java Memory Model* (`java.util.concurrent`), toute écriture effectuée dans une tâche soumise à un `ExecutorService` *happens-before* le retour du `Future.get()` correspondant (et `invokeAll` ne rend la main qu'après l'achèvement de **toutes** les tâches). Le thread moteur voit donc avec certitude toutes les mises à jour des Uber et des clients avant d'entamer la phase suivante.
- **Mesure sur `stress-test` (1 000 ticks après échauffement, ~1 030 clients actifs)** :

| Threads (`engine.workerThreads`) | Temps pour 1 000 ticks | Rythme maximal mesuré | Rythme visé ×16 |
| --- | --- | --- | --- |
| N = 1 | 87 ms | **11 553 ticks/s** | 320 ticks/s (tenu) |
| N = 2 | 132 ms | **7 596 ticks/s** | 320 ticks/s (tenu) |
| N = 4 | 135 ms | **7 411 ticks/s** | 320 ticks/s (tenu) |
| N = 8 | 141 ms | **7 099 ticks/s** | 320 ticks/s (tenu) |

  **Analyse** : Tous les réglages dépassent largement les 320 ticks/s visés, mais on observe que **N = 1 est ici plus rapide que N = 2, 4 ou 8**. La raison est la **granularité très fine** du travail : mettre à jour ~1 000 clients ne prend que quelques dizaines de microsecondes, si bien que le surcoût d'orchestration (`invokeAll`, réveil/synchronisation des threads, contention cache) dépasse le gain du parallélisme (loi d'Amdahl). Par rapport à `parallelStream()` (qui partage le `ForkJoinPool.commonPool()` global sans contrôle du nombre de threads ni du découpage), `ExecutorService` rend ce compromis explicite et réglable.

### Q15. Une ville en damier (tableau 2D `int[rangée][colonne]`)
- **Auteur** : Walid Outaleb.
- **Où** : `map/RoadLayout.java` (`// FAIT Q15`), `settings/Settings.java`, `settings/Scenarios.java`, `simulation.properties`, `scenarios/damier.properties`, test `map/MapGeneratorTest.java`.
- **Structure & mécanisme** : Clé `city.roadLayout = organique | damier` (défaut `organique`) intégrée dans `Settings.City` (donc automatiquement prise en compte dans l'empreinte `MapStore`). `RoadLayout.gridLayout` place `rows × cols` intersections dans un tableau 2D `int[r][c]`, avec un léger décalage aléatoire (`±GRID_JITTER_RATIO` de l'espacement, pas ajusté pour préserver strictement l'espacement minimal et la planarité), relie chaque `(r, c)` à `(r, c+1)` et `(r+1, c)`, puis (**bonus**) retire au hasard jusqu'à 5 % des routes uniquement si un BFS confirme que le graphe reste connexe.
- **Formules d'indexation et nombre de routes** :
  - Position `(r, c)` → indice : $\text{id} = r \times c_{\text{nb}} + c$.
  - Indice `id` → position : $r = \text{id} / c_{\text{nb}}$ (division entière) et $c = \text{id} \bmod c_{\text{nb}}$.
  - Nombre de routes avant retrait sur une grille de $c$ colonnes et $r$ rangées : $r(c - 1) + c(r - 1) = \mathbf{2rc - r - c}$ (arêtes horizontales + verticales).
- **Alternative comparée** : L'échantillonnage de Poisson + graphe de Gabriel (`organique`) coûte $O(I^3)$ (test de cercle vide pour chaque triplet) mais produit un réseau irrégulier réaliste ; la grille 2D coûte seulement **$O(r \cdot c)$** en génération (hors bonus de retrait connexe) et produit des rues droites orthogonales.
- **Comparaison mesurée (`defaut` organique vs `damier`, 16 h 00 simulées, `seed = 42`)** :

| Mode (`city.roadLayout`) | Nœuds | Temps génération | Attente moyenne | Trajet porte-à-porte | Arrivés à 16 h |
| --- | --- | --- | --- | --- | --- |
| `organique` (`defaut`) | 811 | 17 ms | 27,9 min | 95,1 min | 300 |
| `damier` (Q15) | **590** | **2 ms** | **26,6 min** | **81,4 min** | **333** |

  La ville en damier se génère ~8× plus vite, comporte moins de nœuds (590 vs 811) et offre des trajets plus directs (**−13,7 min** porte-à-porte et +33 clients livrés).
