# Réponses écrites : Q5, Q10, Q14

**Membre : Akli Tamani**

Ville par défaut mesurée : 811 nœuds, 917 tronçons, 80 intersections.

---

## Q5. Portrait du graphe (★)

**Où :** `model/CityMap.portrait()` et le record `CityMap.GraphPortrait` (`// FAIT Q5`), affiché dans `Main` après la ligne `[Carte]`.
**Test :** `model/GraphPortraitTest`.

Sortie sur la ville par défaut :
```
[Graphe] 80 intersections, degré moyen 4,65, la plus connectée : 14 (degré 7), 0 culs-de-sac
```

**Mécanisme.** On parcourt une seule fois la liste des intersections. Le degré d'un nœud, c'est
`neighbors(id).length`, lu en O(1) puisque le tableau de voisins a la taille exacte. On accumule la
somme des degrés, le maximum et le nombre de degrés 1. Les points de route sont ignorés : ils ont toujours
2 voisins et feraient tomber la moyenne vers 2.

**Complexité.** O(I) en temps (I = nombre d'intersections), O(1) en mémoire en plus de la liste des identifiants.

**Pourquoi des listes d'adjacence plutôt qu'une matrice ?** Le graphe est très **creux** : chaque nœud a
en moyenne à peine plus de 2 voisins.
- **Matrice** 811 × 811 = 657 721 cases. En `boolean` : environ 650 Ko ; en `int` : environ 2,6 Mo.
  Seulement 2 × 917 = 1 834 cases sur 657 721 (0,3 %) valent « vrai » : presque tout est du vide.
- **Listes d'adjacence `int[][]`** : 1 834 entiers (environ 7 Ko) plus 811 petits tableaux (environ 16 octets
  d'en-tête chacun, environ 13 Ko), donc **environ 20 à 25 Ko** au total, soit environ 30 fois moins.

En plus, parcourir les voisins d'un nœud coûte O(degré) avec une liste, contre O(N) = 811 cases à lire avec
une matrice. Les deux algorithmes du projet (Dijkstra, BFS) passent leur temps à faire exactement ça. La
matrice ne gagne que pour tester « a et b sont-ils voisins ? » en O(1), mais avec des degrés autour de
2 à 7, `areAdjacent` est déjà quasi instantané.

---

## Q10. La zone desservie par un arrêt (★★)

**Où :** nouvelle classe `trip/ServiceArea` (BFS `distancesFrom`, choix de l'arrêt `busiestStop`).
Calculée **une seule fois** dans `ui/MainWindow` (`// FAIT Q10`), puis passée à `StudentPanel` (texte) et à
`MapRenderer` (bonus : halo bleu `Palette.SERVICE_AREA` sous les intersections de la zone, plus gros sous l'arrêt
de départ). K est la constante `ServiceArea.DEFAULT_RADIUS = 10`.
**Test :** `trip/ServiceAreaTest`.

Affiché sur la ville par défaut : **« Zone de 10 min autour de l'arrêt 1 : 16 intersections »** (l'arrêt 1 est
desservi par 3 lignes : 14, 29 et 63).

**Mécanisme.** Parcours en largeur avec une `ArrayDeque` comme file FIFO (`addLast` / `pollFirst`). Un seul
tableau `int[] distance`, rempli de -1, sert à la fois de distance et de « déjà visité ». Un nœud est marqué
**au moment où on l'ajoute** à la file, donc il n'y entre qu'une seule fois.

**Pourquoi la file donne les nœuds dans l'ordre de leur distance ?** Invariant : à tout moment, la file
contient des nœuds à distance d, suivis de nœuds à distance d + 1, jamais autre chose. Au départ, elle ne
contient que `start` (d = 0). Quand on retire un nœud à distance d, on ajoute ses voisins non visités
**à la fin**, à distance d + 1. Comme la file est FIFO, tous les nœuds à d sortent avant le premier nœud à
d + 1. Donc quand un nœud est découvert pour la première fois, c'est forcément par le chemin le plus court
(en nombre de tronçons).

**Complexité.** O(N + A) en temps : chaque nœud entre et sort une fois de la file, et chaque tronçon est
examiné deux fois (une fois par extrémité). O(N) en mémoire : le tableau des distances et la file. Le choix de
l'arrêt (`busiestStop`) et le filtrage des intersections ajoutent O(I). Comme la ville ne change jamais, on le
fait une seule fois au démarrage au lieu de le refaire à chaque image.

---

## Q14. La route des Uber par BFS (★★★)

**Où :** `trip/Roads.bfsRoute` (`// FAIT Q14`). `fastestRoute` appelle maintenant `bfsRoute`, donc les Uber
l'utilisent automatiquement. L'ancienne version Dijkstra est gardée dans `Roads.dijkstraRoute` (visibilité
paquetage) pour la comparaison.
**Test :** `trip/RoadsBfsTest` (route 4 → 2 → 1 → 0 sur `street()`, cas `from == to`, 100 trajets au hasard de
même longueur que Dijkstra).

**Mécanisme.** BFS depuis `from` avec une `ArrayDeque`. Un tableau `int[] previous` (rempli de -1) retient le
prédécesseur de chaque nœud et sert aussi de « déjà visité » (le départ est son propre prédécesseur). On
s'arrête **dès que `to` est découvert**. On reconstruit ensuite le chemin en remontant `previous` depuis `to`
jusqu'à `from`, puis on l'inverse (`Collections.reverse`). Cas particulier : `from == to` renvoie `[from]`.

**Pourquoi le BFS ne marche que si toutes les arêtes ont le même coût ?** Le BFS minimise le **nombre de
tronçons**, pas leur coût. Si chaque tronçon coûte 1 minute, les deux sont identiques. Sinon, il se trompe.
Exemple : A–B coûte 10, A–C coûte 1, C–B coûte 1. Le BFS trouve B directement depuis A (1 tronçon) et renvoie
A → B, qui coûte **10**. Dijkstra renvoie A → C → B, qui coûte **2**.

**Complexité.**
- BFS : O(N + A), sans file de priorité.
- Dijkstra : O((N + A) log N), à cause de la `PriorityQueue`. La version générique du projet ajoute aussi des
  `HashMap<N, Double>` et des objets `Step` / `Entry` créés pour chaque voisin (boxing).

**Mesure** (1 000 routes au hasard sur la ville par défaut, après un échauffement de la JVM) :

| Algorithme | Temps pour 1 000 routes |
|------------|-------------------------|
| BFS (`bfsRoute`)          | ≈ 12 ms |
| Dijkstra (`dijkstraRoute`) | ≈ 79 ms |

Le BFS est environ **6 à 7 fois plus rapide**. Il renvoie des chemins de **même longueur** que Dijkstra
(vérifié sur 100 trajets), mais pas forcément les mêmes nœuds quand plusieurs plus courts chemins existent. Les
temps varient selon la machine : refaites la mesure sur la vôtre pour le rapport.
