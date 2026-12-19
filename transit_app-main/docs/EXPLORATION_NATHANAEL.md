# Mes questions d'exploration



## 1. `model` — les données de la ville
1. Comment trouve-t-on les voisins d'un nœud ? Décrivez la structure de `CityMap.neighbors` et
   expliquez les deux passes de `buildAdjacency`. Pourquoi ne pas utiliser une `List<List<Integer>>` ?
  R: la structure de vile est représenté  d'une manière performante, on évite d'entasser les objets. les deux passes de buildAdjaceny  permettent de 
    compter combien chaque intersetion  a des voisins au  bon endroit et  de ranger les voisins au bon  moment. Par contre, une List<List<Integer>> multiplie les petits objets (int)
    en  mémoire. ces objets sont un  peu partout dans la mémoire,  ce qui  donne beaucoup  de travail au  processeur pour les trouver.

2. `CityMap` n'a aucun *setter* et ses listes sont copiées avec `List.copyOf`. Qu'est-ce que ça
      garantit ? Quel autre paquetage en profite, et sur quel thread ?
    R: CityMap  garantit une concurrence.

3. Quelle est la différence entre un **arrêt**, un **arrêt de correspondance** et un **terminus** ?
      Pour chacun, quelle méthode de `CityMap` le reconnaît ?
    R: Un  Arrêt est  une intersection où passe au  moins une ligne de bus. Et  une correspondance est un  arrêt  où  se croisent au  moins deux lignes différentes. Et un terminus est un bout d'une ligne, 
    là où  le bus fait un demi-tours.

## 2. `settings` — les réglages
1. Où sont les valeurs par défaut ? Que se passe-t-il, pas à pas, quand on choisit `gros-bus` dans la
   fenêtre de lancement (de `ScenarioChooser` jusqu'à `Settings.from`) ?
    R: Les valeurs de référence vivent dans un fichier de ressources (simulation.properties). 
    Quand on choisit un scénario comme gros-bus, on charge ses paramètres par-dessus ces valeurs par défaut pour construire un objet Settings cohérent.

2. Pourquoi les scénarios sont-ils lus comme des **ressources** (`getResourceAsStream`) plutôt que
   comme des fichiers ? Qu'est-ce que ça change quand on lance avec le bouton Play ?
    R: parce que Si on dépendait d'un chemin relatif ou absolu sur le disque, le programme marcherait peut-être sur un poste mais casserait une fois empaqueté en .jar
     ou lancé depuis un autre dossier. Passer par les ressources rend le chargement portable.

3. *Expérience* : créez un scénario avec `fleet.busCapacity = 0`. Que se passe-t-il ? Quelle classe
   l'a refusé, et pourquoi est-ce mieux qu'un plantage plus tard dans la simulation ?
    R: Ce qui se passe si fleet.busCapacity = 0 :
     On veut échouer tôt, au moment de chargement de la configuration, plutôt que de laisser tourner une simulation bancale jusqu'à une division par zéro ou
     des bus qui ne peuvent jamais faire monter personne. Dans notre code, la validation de plage (Keys.integer) bloque déjà cette valeur avant même de créer la flotte.

## 3. `graph` — Dijkstra générique
1. Expliquez le rôle de la `PriorityQueue` dans `ShortestPath.find`. Que contient chaque entrée ?
    R : `PriorityQueue`, Elle garde toujours en tête l'étape la moins coûteuse explorée jusqu'ici, pour avancer dans l'ordre croissant des coûts cumulés.
2. Que sont les entrées « périmées » (*stale*) ? Pourquoi les ignorer plutôt que de les retirer de la file ?
    R: En Java, PriorityQueue ne permet pas de mettre à jour facilement la priorité d'un élément déjà dedans. Plutôt que de parcourir la file pour le retirer,
    on pousse la nouvelle estimation, quand une vieille entrée ressort plus tard, on la saute si elle n'est plus la meilleure distance connue.
3. Complexité  trouvée dans `find` est  **0(n+m)logn)**, n est le nombre de noeuds et  m  est nombre d'arrêts