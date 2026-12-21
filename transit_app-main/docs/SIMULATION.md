# Régler une simulation

Tout ce qui définit **une simulation** (la ville, la flotte, les clients, les tarifs, la vitesse) se
règle dans un **scénario**, sans toucher au code.

> Les constantes _internes_ du code (celles qu'on ne change que pour modifier le modèle lui-même)
> sont décrites à part, dans [`CONSTANTES.md`](CONSTANTES.md).

## Lancer un scénario

**Avec le bouton Play** : lancez `Main` (▶ à côté de `public static void main`). Une fenêtre propose
les scénarios fournis ; choisissez-en un et cliquez sur **Lancer**. **Autre fichier…** ouvre un
fichier de scénario de votre choix.

**Avec Maven**, en ligne de commande :

```bash
mvn compile exec:java
```

```bash
mvn compile exec:java -Dexec.args="chemin/vers/mon-scenario.properties"
```

## Créer son scénario

1. Copiez un fichier de `src/main/resources/scenarios/` sous un nouveau nom, par exemple
   `heure-de-pointe-geante.properties`.
2. Gardez seulement les clés à changer : une clé absente garde sa valeur par défaut.
3. Première ligne : `# Scénario : une phrase qui le décrit` (elle s'affiche dans la fenêtre de choix).
4. Ajoutez son nom à la liste `Scenarios.BUNDLED` (paquetage `settings`). Un test vérifie que la
   liste et les fichiers correspondent.

Une valeur hors plage empêche le démarrage, avec un message qui nomme la clé fautive.

## Les clés

Les valeurs par défaut viennent de `src/main/resources/simulation.properties` (seule source de vérité,
où chaque clé est aussi commentée).

| Clé                         | Défaut | Plage       | Effet                                                                                                                |
| --------------------------- | ------ | ----------- | -------------------------------------------------------------------------------------------------------------------- |
| `seed`                      | 42     | tout entier | Graine du hasard. Même graine = même ville et mêmes arrivées de clients.                                             |
| `city.width`                | 2274   | 800 – 4800  | Largeur de la ville (px). Plus grand = plus de nœuds. Ratio 3:2 conseillé.                                           |
| `city.height`               | 1516   | 600 – 3200  | Hauteur de la ville (px).                                                                                            |
| `city.intersectionSpacing`  | 150    | 80 – 400    | Distance minimale entre intersections. Plus petit = ville plus dense.                                                |
| `city.busLines`             | 7      | 1 – 20      | Lignes de bus voulues (une petite ville peut en recevoir moins ; c'est affiché au démarrage).                        |
| `fleet.busesPerLine`        | 2      | 1 – 10      | Bus par ligne, répartis régulièrement sur l'aller-retour.                                                            |
| `fleet.busCapacity`         | 5      | 1 – 100     | Places par bus. Plein = FULL, il refuse les clients.                                                                 |
| `fleet.ubers`               | 5      | 0 – 100     | Nombre d'Uber (un client à la fois chacun).                                                                          |
| `customers.perMinute`       | 2      | 0 – 100     | Débit de nouveaux clients (par minute simulée) sur les ticks où des clients apparaissent.                            |
| `customers.spawnEveryTicks` | 3      | 1 – 600     | Les clients n'apparaissent qu'un tick sur N. **Débit réel = `perMinute` ÷ `spawnEveryTicks`** (défaut : ≈ 0,67/min). |
| `customers.rushHourFactor`  | 10     | 1 – 50      | Multiplicateur du bouton « Heure de pointe ».                                                                        |
| `customers.terminusShare`   | 0.4    | 0 – 1       | Part des clients en bus qui vont à une **fin de ligne**. Personne n'apparaît à un terminus.                          |
| `customers.offNetworkShare` | 0.15   | 0 – 1       | Part des clients qui partent ou vont **hors réseau** : ils prennent un Uber pour tout le trajet.                     |
| `customers.transferMinutes` | 5      | 0 – 60      | Attente estimée à une correspondance, utilisée pour planifier les trajets.                                           |
| `fares.bus`                 | 3.50   | 0 – 50      | Prix d'un trajet en bus (en $), correspondances incluses.                                                            |
| `fares.uberBase`            | 3.00   | 0 – 50      | Course Uber : montant de base (en $).                                                                                |
| `fares.uberPerMinute`       | 0.60   | 0 – 10      | Course Uber : prix par minute simulée dans la voiture (en $).                                                        |
| `engine.ticksPerSecond`     | 20     | 1 – 200     | Ticks par seconde en ×1 (1 tick = 6 secondes simulées).                                                              |

Changer une clé `city.*` ou `seed` régénère la carte au lancement suivant (quelques dixièmes de seconde).

## Les scénarios fournis et leurs questions de discussion

Laissez tourner chaque scénario au moins jusqu'à 16 h simulées (×16 aide), puis discutez en équipe.
Appuyez vos réponses sur des **chiffres** du tableau de bord.

| Scénario                 | Ce qui change                                                       | Questions de discussion                                                                                                                                                                    |
| ------------------------ | ------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `defaut`                 | La ville resserrée : bus de 5 places, 7 lignes, 5 Uber              | Les files se stabilisent-elles ? Où se forment-elles : aux correspondances, aux arrêts isolés ? Pourquoi là ?                                                                              |
| `gros-bus`               | Bus de 40 places                                                    | Quelle est la capacité **minimale** qui stabilise la file jaune (essayez 5, 8, 12, 20) ? Que deviennent les recettes ? Un bus de 40 places à moitié vide est-il un bon investissement ?    |
| `plus-de-bus`            | 4 bus par ligne (5 places)                                          | Même nombre total de places que des bus de 10 : qu'est-ce qui réduit le plus l'**attente** ? Pourquoi la fréquence compte-t-elle autant que la capacité ?                                  |
| `sans-uber`              | Aucun Uber, aucun client hors réseau                                | Qui perd le plus quand l'Uber disparaît ? Le prix moyen d'un trajet baisse : est-ce une bonne nouvelle pour tout le monde ?                                                                |
| `flotte-uber`            | 5 Uber, 60 % de clients hors réseau                                 | À partir de combien d'Uber la file verte arrête-t-elle de grossir ? Le seuil est-il proportionnel à la demande ? Pourquoi un Uber passe-t-il autant de temps « en route vers le client » ? |
| `correspondances-cheres` | Correspondance estimée à 30 min                                     | Les clients évitent les correspondances : leurs trajets s'allongent-ils ? Les files se déplacent-elles vers d'autres arrêts ? Que dit ce scénario sur le _coût perçu_ d'un trajet ?        |
| `terminus-populaires`    | 90 % des clients vont en bout de ligne                              | Les bus du retour vers le centre sont-ils vides ? Comment une vraie société de transport gérerait-elle ce déséquilibre ?                                                                   |
| `ville-dense`            | Intersections à 100 px                                              | Combien de nœuds de plus ? Temps de chargement, rythme du moteur en ×16, durée des trajets : qu'est-ce qui change, et pourquoi ?                                                           |
| `grande-ville`           | La grande ville d'origine : 2400 × 1600, 8 lignes, bus de 40 places | Plus de lignes et plus de places : la ville est-elle « bien desservie » ? Comment le mesureriez-vous ?                                                                                     |
| `stress-test`            | Très grande ville, 14 lignes, 8 bus/ligne, 40 Uber, 40 clients/min  | Le rythme du moteur tient-il en ×16 ? Quelle partie du code ralentit le plus (indice : combien de demandes chaque Uber trie-t-il) ? La file Uber grossit : la mémoire aussi ?              |

## Les limites de ce modèle

Un modèle simplifie toujours. Ces simplifications sont **voulues**, mais elles limitent ce qu'on peut
conclure. Pour chacune : qu'est-ce qu'elle cache ? Comment la lever ?

| Simplification                                                                         | Ce qu'elle cache                                                                                         | Amélioration possible                                                                    |
| -------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------- |
| Tous les véhicules roulent à la même vitesse (1 tronçon = 1 minute), sans circulation. | Les bouchons, les heures de pointe sur la route, l'avantage des voies réservées aux bus.                 | Une vitesse par tronçon, qui baisse avec le nombre de véhicules.                         |
| Pas de marche à pied.                                                                  | Un client à 2 minutes d'un arrêt prend un Uber pour tout son trajet.                                     | Une marche jusqu'à l'arrêt le plus proche, avec une vitesse de marche.                   |
| Le client choisit son trajet une fois, à l'apparition, et ne change jamais d'avis.     | Un client bloqué derrière des bus pleins devrait pouvoir changer de ligne ou prendre un Uber.            | Recalculer le trajet sur des événements (bus FULL passé, attente trop longue).           |
| Le mode (bus ou Uber) est imposé par l'endroit où le client part et arrive.            | Personne ne choisit l'Uber parce qu'il est pressé, ni le bus parce qu'il est moins cher.                 | Un coût généralisé : prix + valeur du temps × durée, avec des profils de clients.        |
| Les bus suivent un horaire implicite (aller-retour sans fin), sans régulation.         | Les bus d'une ligne finissent par se suivre en paquet (_bus bunching_).                                  | Des départs à intervalles fixes, ou un bus qui attend s'il est trop près du précédent.   |
| Un Uber prend le client le plus proche, chacun pour soi.                               | Une attribution globale peut faire beaucoup mieux (et le client le plus ancien peut attendre longtemps). | Un dispatcher central (question Q12) ou une file « premier arrivé, premier servi » (Q6). |
| La demande est uniforme dans la journée et dans la ville.                              | Les quartiers résidentiels, les centres d'emploi, les heures de pointe réelles.                          | Des zones de demande et un débit qui varie selon l'heure simulée.                        |
| Les tarifs sont fixes.                                                                 | La tarification dynamique, les abonnements, les correspondances payantes.                                | Un tarif Uber qui monte quand la file est longue.                                        |

## Fiche d'expérience — Résultats observés (équipe)

Tous les scénarios ont été exécutés avec la graine par défaut (`seed = 42`, heure de départ `06:00`) jusqu'à **16 h 00 simulées** (6 000 ticks = 600 min simulées), sauf `stress-test` observé à 09 h 20 (2 000 ticks) pour mesurer la charge extrême. Les colonnes incluent nos deux scénarios créés par l'équipe (`deuxBus-quatreUber-deuxLineBus` et `damier`).

| Scénario | Heure simulée | En attente (bus / Uber) | Bus FULL | Attente moyenne | Trajet porte-à-porte | Prix moyen d'un trajet | Rythme du moteur en ×16 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| `defaut` | 16:00 | 49 / 3 | 0 | 27,9 min | 95,1 min | 5,87 $ | 320,0 ticks/s (plafond moteur ≈ 14 836 ticks/s) |
| `gros-bus` (40 places) | 16:00 | 31 / 1 | 0 | 23,6 min | 85,6 min | 6,24 $ | 320,0 ticks/s (plafond ≈ 20 812 ticks/s) |
| `plus-de-bus` (4 bus × 5 pl.) | 16:00 | 18 / 2 | 0 | 13,6 min | 64,9 min | 5,96 $ | 320,0 ticks/s (plafond ≈ 27 125 ticks/s) |
| `sans-uber` | 16:00 | 53 / 0 | 0 | 30,3 min | 106,9 min | 3,50 $ | 320,0 ticks/s (plafond ≈ 34 919 ticks/s) |
| `flotte-uber` (60 % hors réseau) | 16:00 | 15 / 143 | 0 | 51,9 min | 117,1 min | 10,35 $ | 320,0 ticks/s (plafond ≈ 22 251 ticks/s) |
| `correspondances-cheres` (30 min) | 16:00 | 42 / 2 | 0 | 31,0 min | 97,5 min | 6,07 $ | 320,0 ticks/s (plafond ≈ 28 066 ticks/s) |
| `terminus-populaires` (90 %) | 16:00 | 38 / 1 | 0 | 29,4 min | 93,6 min | 6,46 $ | 320,0 ticks/s (plafond ≈ 30 470 ticks/s) |
| `ville-dense` (100 px, 1 178 nœuds) | 16:00 | 34 / 4 | 1 | 26,9 min | 93,4 min | 5,85 $ | 320,0 ticks/s (plafond ≈ 29 638 ticks/s) |
| `deuxBus-quatreUber-deuxLineBus` *(équipe)* | 16:00 | 10 / 2 | 0 | 25,4 min | 57,8 min | 5,73 $ | 320,0 ticks/s (plafond ≈ 34 194 ticks/s) |
| `damier` *(équipe — Q15)* | 16:00 | 29 / 4 | 0 | 26,6 min | 81,4 min | 5,72 $ | 320,0 ticks/s (plafond ≈ 31 534 ticks/s) |
| `stress-test` (2 303 nœuds, 40/min) | 09:20 | 231 / 241 | 0 | 9,9 min | 68,8 min | 5,22 $ | 320,0 ticks/s (plafond ≈ 6 642 ticks/s) |

### Mesure complémentaire sur `gros-bus` (variation de `fleet.busCapacity`)

| Capacité (`fleet.busCapacity`) | En attente (bus / Uber) | Attente moyenne | Trajet porte-à-porte | Recettes totales | Occupation moyenne bus |
| --- | --- | --- | --- | --- | --- |
| 5 places | 49 / 2 | 28,7 min | 93,7 min | 2 099,60 $ | 18,6 % |
| 8 places | 36 / 2 | 24,2 min | 85,3 min | 2 027,40 $ | 14,3 % |
| **12 places** | **27 / 2** | **24,5 min** | **88,3 min** | **2 158,80 $** | **5,4 %** |
| 20 places | 26 / 2 | 24,0 min | 86,0 min | 2 191,80 $ | 3,6 % |
| 40 places (`gros-bus`) | 31 / 1 | 23,6 min | 85,6 min | 2 198,50 $ | 2,7 % |

---

## Réponses aux questions de discussion

- **`defaut`** : À 16 h 00, on compte **49 clients en attente de bus** et seulement **3 en attente d'Uber** (attente moyenne **27,9 min**, record **226,8 min**). Les files jaunes se concentrent surtout aux **arrêts de correspondance** (où se croisent plusieurs lignes et où arrivent les voyageurs en correspondance) et sur les segments à fort trafic vers les terminus, car les bus de 5 places saturent (`FULL`) avant de vider la file.
- **`gros-bus`** : En faisant varier `fleet.busCapacity` (5, 8, 12, 20, 40), la file jaune se stabilise dès **12 places** (27 en attente contre 49 à 5 places ; au-delà, passer à 20 ou 40 places ne fait plus baisser l'attente moyenne, bloquée autour de **23,6–24,5 min**). Les recettes montent légèrement (de ~1 883–2 100 $ à **2 198,50 $**) parce que davantage de clients arrivent avant 16 h 00 (335 contre 300), mais l'occupation moyenne tombe à **2,7 %** : un bus de 40 places roulant presque vide est donc un **mauvais investissement** comparé à des véhicules de 12 places.
- **`plus-de-bus`** : Avec 4 bus de 5 places par ligne (même nombre total de places assises que 2 bus de 10 places), l'attente moyenne chute de moitié : **13,6 min** (contre **24,5 min** pour 2 bus de 12 places), la file bus tombe à **18 clients**, et le trajet porte-à-porte passe de 88,3 min à **64,9 min**. La **fréquence** est déterminante car même si un bus n'est jamais plein, un client arrivé au hasard attend en moyenne un demi-intervalle entre deux passages ; doubler le nombre de bus divise directement cet intervalle par deux.
- **`sans-uber`** : Le prix moyen tombe exactement à **3,50 $** (le tarif bus fixe, contre 5,87 $ par défaut), mais les recettes s'effondrent à **1 190,00 $** (vs 1 882,70 $) et le trajet porte-à-porte s'allonge à **106,9 min** (+11,8 min) avec **53 clients en attente**. Les grands perdants sont les résidents **hors réseau** (qui n'ont plus aucun accès direct dans la réalité sans marche à pied) ainsi que les voyageurs pressés ; un prix moyen bas n'est donc pas une bonne nouvelle pour tout le monde s'il sacrifie la desserte et les temps de trajet.
- **`flotte-uber`** : Avec 5 Uber pour 60 % de clients hors réseau, la file verte explose à **143 clients en attente** à 16 h 00 (attente moyenne **51,9 min**, plus longue attente **511,7 min**, seulement 221 livrés sur 384). Les Uber passent une grande partie de leur temps **« en route à vide vers le client »** parce que chaque véhicule ne transporte qu'un client à la fois et repart d'un point de dépôt éloigné vers le prochain appel. Le seuil de stabilisation n'est pas strictement linéaire par rapport à la demande : ajouter des Uber réduit aussi la distance moyenne d'approche à vide (effet d'échelle spatiale), ce qui améliore le débit par véhicule.
- **`correspondances-cheres`** : En portant la pénalité de correspondance à 30 min, le planificateur (`TripPlanner`) privilégie les itinéraires sans changement même s'ils comptent plus de tronçons. L'attente moyenne monte à **31,0 min** (vs 27,9 min) et le trajet porte-à-porte à **97,5 min** (+2,4 min) ; les files se déplacent des pôles de correspondance vers les arrêts directs des lignes longues. Cela montre que le **coût perçu** (pénalité psychologique d'une correspondance) modifie fortement la répartition de la charge sur le réseau.
- **`terminus-populaires`** : Avec 90 % des trajets orientés vers une fin de ligne, la charge devient asymétrique : les bus qui quittent le centre vers les terminus sont pleins (occupation globale **21,4 %**, record d'attente **272,4 min**) tandis que les bus en sens retour roulent quasi à vide. Une vraie société de transport gérerait ce déséquilibre par des **services express / partiels** (retour haut-le-pied sans arrêts), des **lignes de renfort en pointe**, ou une tarification/horaire asymétrique.
- **`ville-dense`** : Passer l'espacement à 100 px fait grimper la carte de **811 à 1 178 nœuds** (+45 %), le temps de génération double (30 ms vs 17 ms), mais le rythme en ×16 reste parfaitement tenu à **320,0 ticks/s** (plafond ~29 638 ticks/s). Les trajets restent proches (**93,4 min** vs 95,1 min) mais l'occupation moyenne triple presque (**32,9 %** vs 10,0 %) car plus d'arrêts alimentent les mêmes 7 lignes.
- **`deuxBus-quatreUber-deuxLineBus` (scénario de l'équipe)** : En concentrant l'offre sur 2 lignes avec des bus spacieux (20 places) et 4 Uber, les trajets sont nettement plus courts (**57,8 min** porte-à-porte) et les files restent très faibles (**10 bus / 2 Uber**), avec une bonne occupation (**30,0 %**).
- **`stress-test`** : Sur 2 303 nœuds avec 40 clients/min, le moteur tient toujours **320,0 ticks/s** en ×16 (plafond mesuré à **~6 642 ticks/s**, contre >25 000 ticks/s sur les petits scénarios — soit ~4× plus lent). Le goulot principal est la **phase Uber** : chaque Uber libre trie toutes les demandes ouvertes (`Uber.claimNearestRequest` en O(C log C) par Uber, soit O(U · C log C) par tick) et la file verte qui grossit (241 clients en attente dès 09 h 20) fait aussi croître la consommation mémoire (`List<Customer>`, `PatienceEntry`, `Snapshot`).

---

## Analyse des limites du modèle

| # | Limite du modèle | Effet concret sur nos conclusions | Amélioration proposée |
| --- | --- | --- | --- |
| 1 | **Vitesse constante (1 tronçon = 1 min), aucune congestion routière** | Surestime l'efficacité d'ajouter des véhicules (`plus-de-bus`, grande flotte Uber) : dans la réalité, multiplier les Uber crée des bouchons qui ralentissent aussi les bus, ce qui masquerait l'avantage des voies réservées. | Associer un temps de parcours dynamique par arête croissant avec le nombre de véhicules présents sur le tronçon, et une priorité sur les couloirs bus. |
| 2 | **Absence totale de marche à pied** | Gonfle artificiellement la demande Uber dans `flotte-uber` et exagère la perte de service dans `sans-uber` : un client situé à 2 minutes d'un arrêt est forcé de prendre un Uber pour tout le trajet au lieu de marcher. | Autoriser des trajets intermodaux `WalkRide + BusRide` jusqu'à un rayon de marche maximal (ex. 5–10 min à vitesse réduite). |
| 3 | **Choix modal et itinéraire figés à la naissance du client** | Dans `defaut` ou `correspondances-cheres`, un client bloqué derrière plusieurs bus `FULL` ne se rabat jamais sur une autre ligne ni sur un Uber, ce qui exagère les temps d'attente extrêmes (records > 220 min). | Déclencher un recalcul d'itinéraire (ou bascule vers Uber) après un nombre donné de refus `FULL` ou un seuil d'attente dépassé. |
| 4 | **Demande uniforme dans le temps et dans l'espace** | Les résultats à 16 h 00 reflètent un régime stationnaire artificiel ; on ne voit pas les vagues réelles de pointe matin/soir ni la saturation localisée des quartiers résidentiels vers le centre-ville (seul `terminus-populaires` l'approxime). | Introduire des matrices origine-destination par zone (résidentiel / emploi) et un profil horaire variable de `customers.perMinute`. |
| 5 | **Tarifs fixes et absence de coûts d'exploitation** | Dans `gros-bus` et `plus-de-bus`, on compare seulement les **recettes brutes** (2 198 $ vs 2 018 $) sans soustraire le coût des chauffeurs, du carburant et de l'achat des véhicules : un scénario déficitaire peut paraître rentable. | Ajouter un modèle de coûts par véhicule-heure et par place, ainsi qu'une tarification dynamique Uber (*surge pricing*) liée à la longueur de la file. |
