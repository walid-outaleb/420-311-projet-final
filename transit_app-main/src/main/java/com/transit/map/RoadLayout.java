package com.transit.map;

import com.transit.model.Edge;
import com.transit.settings.Settings;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * Les intersections et les routes qui les relient, avant le découpage en tronçons.
 *
 * @param intersections positions des intersections ; l'indice d'une intersection est son identifiant
 * @param roads         routes non orientées entre indices d'intersections
 */
record RoadLayout(List<Point> intersections, List<Edge> roads) {

    /** Aucune intersection plus près que ça du bord de la carte. */
    static final double MARGIN = 150;
    /** Points tirés au hasard par l'échantillonneur ; assez pour remplir même la ville la plus dense permise. */
    static final int SAMPLING_ATTEMPTS = 30_000;
    /** Décalage aléatoire maximal en fraction de l'espacement pour le mode damier (Q15). */
    static final double GRID_JITTER_RATIO = 0.06;
    /** Fraction maximale de routes candidates au retrait aléatoire en mode damier (bonus Q15). */
    static final double GRID_REMOVAL_RATIO = 0.05;

    record Point(double x, double y) {
        double distanceTo(Point o) {
            return Math.hypot(x - o.x, y - o.y);
        }
    }

    // FAIT Q15 (★★★) : second mode de génération : une ville en damier (tableau 2D) — voir docs/QUESTIONS.md
    static RoadLayout generate(Settings.City city, Random rng) {
        if ("damier".equalsIgnoreCase(city.roadLayout())) {
            return gridLayout(city, rng);
        }
        List<Point> intersections = sampleIntersections(city, rng);
        return new RoadLayout(intersections, gabrielGraph(intersections));
    }

    /**
     * Génère une ville en damier à l'aide d'un tableau 2D {@code int[rangée][colonne]} (Q15).
     *
     * <p>Chaque intersection est légèrement décalée au hasard tout en préservant l'espacement minimal et la
     * planarité, puis quelques routes sont retirées au hasard sans jamais casser la connexité du graphe.
     */
    static RoadLayout gridLayout(Settings.City city, Random rng) {
        double maxJitter = city.intersectionSpacing() * GRID_JITTER_RATIO;
        double step = city.intersectionSpacing() + 2 * maxJitter;
        double usableWidth = city.width() - 2 * (MARGIN + maxJitter);
        double usableHeight = city.height() - 2 * (MARGIN + maxJitter);

        int cols = Math.max(2, (int) Math.floor(usableWidth / step) + 1);
        int rows = Math.max(2, (int) Math.floor(usableHeight / step) + 1);

        double startX = (city.width() - (cols - 1) * step) / 2.0;
        double startY = (city.height() - (rows - 1) * step) / 2.0;

        int[][] grid = new int[rows][cols];
        List<Point> intersections = new ArrayList<>(rows * cols);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                double dx = (rng.nextDouble() * 2 - 1) * maxJitter;
                double dy = (rng.nextDouble() * 2 - 1) * maxJitter;
                grid[r][c] = intersections.size();
                intersections.add(new Point(startX + c * step + dx, startY + r * step + dy));
            }
        }

        List<Edge> roads = new ArrayList<>(rows * (cols - 1) + (rows - 1) * cols);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (c + 1 < cols) {
                    roads.add(new Edge(grid[r][c], grid[r][c + 1]));
                }
                if (r + 1 < rows) {
                    roads.add(new Edge(grid[r][c], grid[r + 1][c]));
                }
            }
        }

        // Bonus Q15 : retire quelques routes au hasard en vérifiant par BFS que la ville reste connexe
        int removals = (int) Math.round(roads.size() * GRID_REMOVAL_RATIO);
        List<Edge> candidates = new ArrayList<>(roads);
        Collections.shuffle(candidates, rng);
        int removed = 0;
        for (Edge candidate : candidates) {
            if (removed >= removals) {
                break;
            }
            roads.remove(candidate);
            if (isConnected(intersections.size(), roads)) {
                removed++;
            } else {
                roads.add(candidate);
            }
        }
        return new RoadLayout(intersections, roads);
    }

    /** Vérifie par parcours en largeur que toutes les intersections restent atteignables depuis 0. */
    private static boolean isConnected(int nodeCount, List<Edge> roads) {
        List<List<Integer>> adj = new ArrayList<>(nodeCount);
        for (int i = 0; i < nodeCount; i++) {
            adj.add(new ArrayList<>(4));
        }
        for (Edge e : roads) {
            adj.get(e.a()).add(e.b());
            adj.get(e.b()).add(e.a());
        }
        boolean[] visited = new boolean[nodeCount];
        Deque<Integer> queue = new ArrayDeque<>();
        visited[0] = true;
        queue.addLast(0);
        int seen = 1;
        while (!queue.isEmpty()) {
            int cur = queue.pollFirst();
            for (int next : adj.get(cur)) {
                if (!visited[next]) {
                    visited[next] = true;
                    seen++;
                    queue.addLast(next);
                }
            }
        }
        return seen == nodeCount;
    }

    /**
     * Échantillonnage de Poisson par « lancer de fléchettes » : on garde un point au hasard seulement s'il est loin de tous les autres.
     */
    static List<Point> sampleIntersections(Settings.City city, Random rng) {
        List<Point> points = new ArrayList<>();
        double minX = MARGIN, maxX = city.width() - MARGIN;
        double minY = MARGIN, maxY = city.height() - MARGIN;
        for (int attempt = 0; attempt < SAMPLING_ATTEMPTS; attempt++) {
            Point candidate = new Point(minX + rng.nextDouble() * (maxX - minX), minY + rng.nextDouble() * (maxY - minY));
            if (points.stream().allMatch(p -> p.distanceTo(candidate) >= city.intersectionSpacing())) {
                points.add(candidate);
            }
        }
        return points;
    }

    /**
     * La route (i, j) existe si et seulement si aucun autre point n'est dans le cercle de diamètre [i, j].
     * Le résultat est planaire et contient l'arbre couvrant minimal, donc il est connexe.
     */
    static List<Edge> gabrielGraph(List<Point> points) {
        List<Edge> roads = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            for (int j = i + 1; j < points.size(); j++) {
                if (circleIsEmpty(points, i, j)) {
                    roads.add(new Edge(i, j));
                }
            }
        }
        return roads;
    }

    /** Test de Gabriel : aucun autre point dans le cercle de diamètre [i, j]. */
    private static boolean circleIsEmpty(List<Point> points, int i, int j) {
        Point p = points.get(i), q = points.get(j);
        Point center = new Point((p.x() + q.x()) / 2, (p.y() + q.y()) / 2);
        double radius = p.distanceTo(q) / 2;
        for (int k = 0; k < points.size(); k++) {
            if (k != i && k != j && points.get(k).distanceTo(center) < radius) {
                return false;
            }
        }
        return true;
    }
}
