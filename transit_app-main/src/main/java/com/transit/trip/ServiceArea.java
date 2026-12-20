package com.transit.trip;

import com.transit.model.CityMap;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.Set;
import java.util.TreeSet;

/**
 * Q10 : la zone desservie par un arrêt, c'est-à-dire les intersections qu'on atteint en
 * {@code radius} tronçons ou moins. Chaque tronçon prend une minute : K tronçons = K minutes.
 *
 * <p>La ville ne change jamais : la zone est calculée une seule fois, au démarrage, puis seulement lue
 * (par le tableau de bord et par la carte). L'objet est immuable.
 *
 * @param stop          l'arrêt de départ
 * @param radius        la distance maximale, en tronçons (= minutes)
 * @param intersections les intersections de la zone (l'arrêt de départ compris), triées
 */
public record ServiceArea(int stop, int radius, Set<Integer> intersections) {

    /** Rayon de la zone affichée : 10 tronçons, donc 10 minutes. */
    public static final int DEFAULT_RADIUS = 10;
    /** Distance d'un nœud que le parcours n'a pas atteint. */
    public static final int UNREACHED = -1;

    public ServiceArea {
        intersections = Collections.unmodifiableSet(new TreeSet<>(intersections));
    }

    /** La zone de {@link #DEFAULT_RADIUS} minutes autour de l'arrêt desservi par le plus de lignes. */
    public static ServiceArea aroundBusiestStop(CityMap map) {
        return around(map, busiestStop(map), DEFAULT_RADIUS);
    }

    /** Les intersections à {@code radius} tronçons ou moins de {@code start}. */
    public static ServiceArea around(CityMap map, int start, int radius) {
        int[] distance = distancesFrom(map, start);
        Set<Integer> inside = new TreeSet<>();
        for (int id : map.intersectionIds()) {
            if (distance[id] != UNREACHED && distance[id] <= radius) {
                inside.add(id);
            }
        }
        return new ServiceArea(start, radius, inside);
    }

    /**
     * Parcours en largeur (BFS) depuis {@code start}.
     *
     * <p>Le tableau {@code distance} sert à la fois de distance et de « déjà visité » : un nœud est marqué
     * au moment où on l'<b>ajoute</b> à la file, donc il n'y entre qu'une seule fois. La file renvoie les
     * nœuds dans l'ordre de leur distance : on y trouve toujours des nœuds à d, puis des nœuds à d + 1.
     *
     * <p>Complexité : O(N + A) en temps (chaque nœud sort une fois de la file, chaque tronçon est regardé
     * deux fois, une par extrémité) ; O(N) en mémoire (le tableau et la file).
     *
     * @return pour chaque nœud, sa distance en tronçons depuis {@code start}, ou {@link #UNREACHED}
     */
    public static int[] distancesFrom(CityMap map, int start) {
        int[] distance = new int[map.nodeCount()];
        Arrays.fill(distance, UNREACHED);
        Deque<Integer> queue = new ArrayDeque<>();
        distance[start] = 0;
        queue.addLast(start);
        while (!queue.isEmpty()) {
            int node = queue.pollFirst();
            for (int next : map.neighbors(node)) {
                if (distance[next] == UNREACHED) {
                    distance[next] = distance[node] + 1;
                    queue.addLast(next);
                }
            }
        }
        return distance;
    }

    /**
     * L'arrêt desservi par le plus de lignes ({@code map.linesAt(id).size()}). En cas d'égalité, le plus
     * petit numéro, pour que le choix soit toujours le même.
     *
     * @throws IllegalStateException si la carte n'a aucun arrêt
     */
    public static int busiestStop(CityMap map) {
        int best = UNREACHED;
        int bestLines = 0;
        for (int id : map.intersectionIds()) {
            int lines = map.linesAt(id).size();
            if (lines > bestLines) {
                bestLines = lines;
                best = id;
            }
        }
        if (best == UNREACHED) {
            throw new IllegalStateException("La carte n'a aucun arrêt de bus");
        }
        return best;
    }

    public boolean contains(int nodeId) {
        return intersections.contains(nodeId);
    }

    /** Texte du tableau de bord, ex. « Zone de 10 min autour de l'arrêt 23 : 18 intersections ». */
    public String describe() {
        return "Zone de " + radius + " min autour de l'arrêt " + stop + " : " + intersections.size() + " intersections";
    }
}
