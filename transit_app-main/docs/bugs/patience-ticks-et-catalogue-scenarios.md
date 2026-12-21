# Confusion ticks réels / minutes simulées pour la patience (Q8) et désynchronisation du scénario d'équipe

**Trouvé par** : Walid Outaleb — **Corrigé par** : Walid Outaleb — **Commits de la correction** : `794b0be` et `ded5fe9`

## Symptôme

1. Au lancement de `mvn test`, la suite échouait avec **1 échec et 3 erreurs** (`SettingsTest`, `ScenariosRunTest` et `SimulationBugQ8Q11Test`) : `Ressource introuvable : /scenarios/simulationTest.properties` et `IllegalArgumentException: Customer 1 has nowhere to go`.
2. Dans la simulation, aucun client n'abandonnait jamais dans un délai réaliste, même en réduisant la capacité des bus, et la durée d'attente avant abandon changeait si on modifiait `engine.ticksPerSecond` !

## Étapes pour reproduire

1. Exécuter `mvn test` sur le commit `483afdd` : `SettingsTest` et `ScenariosRunTest` échouent immédiatement sur `/scenarios/simulationTest.properties`, et `SimulationBugQ8Q11Test` plante sur la construction de `Customer` avec `List.of()`.
2. Créer deux simulations avec la même patience configurée (10 minutes simulées), l'une avec `engine.ticksPerSecond = 20` et l'autre avec `engine.ticksPerSecond = 100`, puis faire tourner 300 ticks (`30` minutes simulées).

## Résultat attendu / obtenu

- **Attendu** : tous les tests de scénario passent ; une patience de 10 minutes simulées correspond toujours à `10 × Time.TICKS_PER_SIM_MINUTE = 100` ticks, indépendamment de la cadence réelle `engine.ticksPerSecond`.
- **Obtenu (avant correction)** : `Scenarios.BUNDLED` pointait encore sur l'ancien nom `simulationTest` après le renommage en `deuxBus-quatreUber-deuxLineBus.properties` (qui utilisait en plus une clé invalide `fares.uber` au lieu de `fares.uberBase`) ; dans `Simulation`, `patienceTicks` était codé en dur à `(long) settings.ticksPerSecond() * 60 * 5`, ce qui donnait **6 000 ticks** à 20 ticks/s (10 heures simulées !) et **30 000 ticks** à 100 ticks/s (50 heures simulées !).

## Recherche

1. Exécution de `mvn test` pour isoler les 4 erreurs exactes et lecture des stack traces (`Scenarios.java:42`, `Customer.java:55`, `SimulationBugQ8Q11Test.java:32`).
2. Inspection de l'historique Git (`git log -p 64e1b1e..HEAD` et `git diff 1fd1797..main`) montrant le renommage du fichier `.properties` dans `64e1b1e` sans mise à jour de `Scenarios.BUNDLED`.
3. Relecture du constructeur de `Simulation.java` (ligne 72) et comparaison avec `model/Time.java` (`TICKS_PER_SIM_MINUTE = 10`), révélant la confusion entre ticks par seconde réelle et ticks par minute simulée.

## Cause

- Dans `Simulation.java`, `patienceTicks` utilisait `settings.ticksPerSecond() * 60 * 5` (cadence d'affichage temps réel) au lieu de la clé `customers.patienceMinutes` convertie avec `Time.TICKS_PER_SIM_MINUTE`.
- Dans `Scenarios.java`, la liste `BUNDLED` contenait encore `"simulationTest"` et `deuxBus-quatreUber-deuxLineBus.properties` contenait `fares.uber` au lieu de `fares.uberBase`.
- Dans `SimulationBugQ8Q11Test.java`, les `Customer` recevaient un trajet vide (`List.of()`) et la réflexion assignait un `Customer.State` directement dans un champ de type `AtomicReference<State>`.

## Correction

- Remplacé le calcul en dur par la clé de scénario validée `customers.patienceMinutes` (`[10 .. 600]`) dans `simulation.properties` et `Settings.Customers`, convertie en ticks simulés par `(long) settings.customers().patienceMinutes() * Time.TICKS_PER_SIM_MINUTE` dans `Simulation.java`.
- Mis à jour `Scenarios.BUNDLED` avec `"deuxBus-quatreUber-deuxLineBus"` et corrigé `fares.uberBase` + l'en-tête `# Scénario :` dans le fichier `.properties`.
- Corrigé `SimulationBugQ8Q11Test` pour fournir un trajet valide et manipuler correctement l'`AtomicReference<State>`.

## Test de non-régression

`ConcurrencyAndPatienceRegressionTest.patienceExpirationUsesSimulatedMinutesNotRealTicksPerSecond` (dans `src/test/java/com/transit/engine/`) : vérifie qu'avec `customers.patienceMinutes = 10`, les abandons surviennent dès 300 ticks et sont strictement identiques pour `engine.ticksPerSecond = 20` et `engine.ticksPerSecond = 100`, et vérifie le chargement du scénario `deuxBus-quatreUber-deuxLineBus`.
