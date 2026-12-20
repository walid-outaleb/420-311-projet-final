package com.transit.trip;

import com.transit.graph.ShortestPath;
import com.transit.graph.ShortestPath.Step;
import com.transit.model.CityMap;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Rouler sur le réseau routier (les Uber). Chaque tronçon coûte une minute simulée.
 */
public final class Roads {

    /** Prédécesseur d'un nœud pas encore visité par le BFS. */
    private static final int NOT_VISITED = -1;

    private Roads() {
    }

    // FAIT Q14 (★★★) : trouver la route par un parcours en largeur (BFS) au lieu de Dijkstra — voir docs/QUESTIONS.md
    /**
     * Tous les tronçons coûtent une minute : un BFS suffit pour trouver un plus court chemin.
     *
     * @return les nœuds de {@code from} à {@code to}, les deux inclus (le réseau est connexe)
     */
    public static List<Integer> fastestRoute(CityMap map, int from, int to) {
        return bfsRoute(map, from, to);
    }

    /**
     * Plus court chemin en nombre de tronçons, par un parcours en largeur qui s'arrête dès qu'il atteint
     * {@code to}.
     *
     * <p>{@code previous[n]} retient le nœud d'où l'on a atteint {@code n} ; il sert aussi de « déjà visité ».
     * Un nœud est marqué quand on l'<b>ajoute</b> à la file (pas quand on le retire) : il n'y entre donc
     * qu'une fois. Le départ est son propre prédécesseur, ce qui le marque sans ambiguïté.
     *
     * <p>Complexité : O(N + A) en temps dans le pire cas, O(N) en mémoire. Pas de file de priorité,
     * donc pas de facteur log comme pour Dijkstra.
     *
     * @return les nœuds de {@code from} à {@code to}, les deux inclus ({@code [from]} si {@code from == to})
     * @throws IllegalStateException si {@code to} n'est pas atteignable
     */
    public static List<Integer> bfsRoute(CityMap map, int from, int to) {
        if (from == to) {
            return List.of(from);
        }
        int[] previous = new int[map.nodeCount()];
        Arrays.fill(previous, NOT_VISITED);
        Deque<Integer> queue = new ArrayDeque<>();
        previous[from] = from;
        queue.addLast(from);
        while (!queue.isEmpty()) {
            int node = queue.pollFirst();
            for (int next : map.neighbors(node)) {
                if (previous[next] == NOT_VISITED) {
                    previous[next] = node;
                    if (next == to) {
                        return walkBack(previous, from, to);
                    }
                    queue.addLast(next);
                }
            }
        }
        throw new IllegalStateException("Aucune route de " + from + " à " + to);
    }

    /** Remonte les prédécesseurs de {@code to} jusqu'à {@code from}, puis inverse pour aller de from à to. */
    private static List<Integer> walkBack(int[] previous, int from, int to) {
        List<Integer> path = new ArrayList<>();
        for (int n = to; n != from; n = previous[n]) {
            path.add(n);
        }
        path.add(from);
        Collections.reverse(path);
        return List.copyOf(path);
    }

    /**
     * L'ancienne version, par Dijkstra. Gardée pour comparer avec le BFS (tests et mesures de temps).
     *
     * @return les nœuds de {@code from} à {@code to}, les deux inclus
     */
    static List<Integer> dijkstraRoute(CityMap map, int from, int to) {
        return ShortestPath.find(List.of(from), n -> n == to, n -> steps(map, n)).orElseThrow().nodes();
    }

    private static List<Step<Integer>> steps(CityMap map, int node) {
        List<Step<Integer>> steps = new ArrayList<>();
        for (int next : map.neighbors(node)) {
            steps.add(new Step<>(next, 1));
        }
        return steps;
    }
}
