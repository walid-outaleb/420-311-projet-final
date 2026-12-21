# Rapport de projet — CarNBus (420-311)

**Équipe :** Akli Tamani · Nathanaël Jules Mugara · Walid Outaleb

---

## Index des livrables (selon `docs/BAREME.md`)

| Partie | Points | Fichiers livrés |
| --- | ---: | --- |
| **A. Expérimentation** | 15 | [`SIMULATION.md`](SIMULATION.md) (fiche d'expérience sur 11 scénarios dont 2 scénarios d'équipe, réponses chiffrées à toutes les questions de discussion, analyse de 5 limites du modèle) + scénarios `deuxBus-quatreUber-deuxLineBus.properties` et `damier.properties` |
| **B. Exploration** | 20 | [`REPONSES_EXPLORATION.md`](REPONSES_EXPLORATION.md) (toutes les 10 sections avec classes/méthodes, schémas, tableau de concurrence et expériences) + [`EXPLORATION_NATHANAEL.md`](EXPLORATION_NATHANAEL.md) |
| **C. Développement (15/15)** | 36 | [`REPONSES_DEVELOPPEMENT.md`](REPONSES_DEVELOPPEMENT.md) (Q1–Q4, Q6–Q9, Q11–Q13, Q15) + [`REPONSES_Q5_Q10_Q14.md`](REPONSES_Q5_Q10_Q14.md) (Q5, Q10, Q14) |
| **D. Tests et débogage** | 14 | Tests unitaires dans les 3 paquetages (`trip`, `agent`, `settings`) + `model`, tests de concurrence/fonctionnalités, et rapports de bugs dans [`docs/bugs/`](bugs/) |
| **E. Contribution** | 15 | Historique Git individuel de chaque membre |

---

## Répartition des 15 questions de développement (Partie C)

| Question | Niveau | Auteur(s) | Classe(s) principale(s) |
| --- | :---: | --- | --- |
| **Q1** Plus longue attente (`AtomicLong`) | ★ | Nathanaël Jules Mugara *(finalisation & UI : Walid Outaleb)* | `metrics/Metrics`, `engine/Snapshot`, `ui/StudentPanel` |
| **Q2** Clients en attente par ligne (`HashMap`) | ★ | **Walid Outaleb** | `engine/Snapshot`, `ui/StudentPanel` |
| **Q3** Taux d'occupation des bus | ★ | **Walid Outaleb** | `engine/Snapshot`, `ui/StudentPanel` |
| **Q4** Enregistrer la séance (JDBC) | ★ | **Walid Outaleb** | `metrics/RunLog`, `ui/DashboardPanel`, `engine/Simulation` |
| **Q5** Portrait du graphe (`int[][]`) | ★ | Akli Tamani | `model/CityMap`, `Main` |
| **Q6** Dispatch Uber FIFO (`ArrayDeque`) | ★★ | **Walid Outaleb** | `agent/UberRequests`, `agent/Uber`, `settings/Settings` |
| **Q7** Cache des itinéraires (`HashMap`) | ★★ | **Walid Outaleb** | `trip/TripPlanner` |
| **Q8** Clients qui abandonnent (`PriorityQueue`) | ★★ | Nathanaël Jules Mugara *(clé réglage, fix unité & UI : Walid Outaleb)* | `engine/Simulation`, `engine/PatienceEntry`, `agent/Customer` |
| **Q9** Interroger la ville en SQL | ★★ | **Walid Outaleb** | `map/CityReport`, `Main`, `ui/StudentPanel` |
| **Q10** Zone desservie par BFS (`ArrayDeque`) | ★★ | Akli Tamani | `trip/ServiceArea`, `ui/MapRenderer`, `ui/StudentPanel` |
| **Q11** Journal des événements (`ConcurrentLinkedQueue`) | ★★★ | Nathanaël Jules Mugara *(classes `Event`/`EventLog` & UI : Walid Outaleb)* | `engine/Event`, `engine/EventLog`, `agent/Customer`, `ui/StudentPanel` |
| **Q12** Dispatcher central (`PriorityQueue` de paires) | ★★★ | **Walid Outaleb** | `engine/Dispatcher`, `engine/Simulation`, `agent/Uber` |
| **Q13** Remplacer `parallelStream` (`ExecutorService`) | ★★★ | **Walid Outaleb** | `engine/Simulation`, `settings/Settings` |
| **Q14** Route des Uber par BFS | ★★★ | Akli Tamani | `trip/Roads` |
| **Q15** Ville en damier (tableau 2D) | ★★★ | **Walid Outaleb** | `map/RoadLayout`, `settings/Settings`, `scenarios/damier.properties` |

---

## Partie D — Résumé des tests unitaires et bugs documentés

### Trois tests unitaires dans trois paquetages différents (`docs/TESTS.md`)

1. **Paquetage `trip`** — `src/test/java/com/transit/trip/FaresAndAdjacentStopTest.java` *(Walid Outaleb)* :
   - **Comportement vérifié** : `Fares` calcule correctement des tarifs nuls (0 cent) pour bus et Uber et `TripPlanner.planByBus` retourne une seule course `BusRide` entre deux arrêts voisins sur la même ligne.
   - **Cas limite couvert** : tarifs entièrement à zéro (`new Fares(0, 0, 0)`) sur un trajet Uber de 0 min et de 25 min, et pénalité de correspondance élevée (30 min) sans effet sur deux arrêts voisins.

2. **Paquetage `agent`** — `src/test/java/com/transit/agent/MovementAndBusEdgeTest.java` *(Walid Outaleb)* :
   - **Comportement vérifié** : `Movement.previousX()`/`previousY()` à l'arrêt coïncident avec la position courante, un `Bus` traversant un `ROAD_POINT` n'est pas considéré à un arrêt (`isAtStop() == false`), et un `Customer` dont aucun bus ne dessert la ligne reste `WAITING`.
   - **Cas limite couvert** : véhicule immobile avant son premier déplacement (aucun `step()` effectué) et client demandant une ligne inexistante (`99`) qui ne quitte jamais l'état `WAITING`.

3. **Paquetage `settings`** — `src/test/java/com/transit/settings/KeysValidationTest.java` *(Walid Outaleb)* :
   - **Comportement vérifié** : `Keys.integer` et `Keys.decimal` rejettent des valeurs non numériques (`"abc"`, `"pas-un-decimal"`) avec une `IllegalArgumentException` dont le message nomme la clé fautive.
   - **Cas limite couvert** : valeur composée uniquement d'espaces (`"   "`) rejetée comme clé manquante en citant le nom exact de la clé (`engine.ticksPerSecond`).

*(Tests complémentaires de l'équipe : `model/CityMapTerminalsTest`, `model/GraphPortraitTest`, `trip/ServiceAreaTest`, `trip/RoadsBfsTest`, `trip/TripPlannerCacheTest`, `agent/UberFifoDispatchTest`, `metrics/RunLogTest`, `map/CityReportTest`, `engine/DispatcherTest`, `engine/ExecutorServiceTest`, `engine/ConcurrencyAndPatienceRegressionTest`.)*

### Bugs documentés

1. [`docs/bugs/patience-ticks-et-catalogue-scenarios.md`](bugs/patience-ticks-et-catalogue-scenarios.md) *(Walid Outaleb)* — Confusion entre `engine.ticksPerSecond` (cadence réelle) et `Time.TICKS_PER_SIM_MINUTE` (temps simulé) dans la patience Q8 + désynchronisation de `Scenarios.BUNDLED` / `fares.uberBase`. Test de non-régression : `ConcurrencyAndPatienceRegressionTest.patienceExpirationUsesSimulatedMinutesNotRealTicksPerSecond`.
2. [`docs/bugs/simulation_phase4_events and arrived.md`](bugs/simulation_phase4_events%20and%20arrived.md) *(Nathanaël Jules Mugara)* — Retrait prématuré des `ARRIVED` et effacement des événements récents dans `Simulation`. Test de non-régression : `SimulationBugQ8Q11Test` (corrigé et vert).
