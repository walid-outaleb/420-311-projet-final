package com.transit.trip;

import com.transit.model.CityMap;
import com.transit.model.TestMaps;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Q14 : la route des Uber par BFS. */
class RoadsBfsTest {

    private static final int RANDOM_ROUTES = 100;

    @Test
    void routeOnStreetFromFourToZero() {
        assertEquals(List.of(4, 2, 1, 0), Roads.bfsRoute(TestMaps.street(), 4, 0));
    }

    @Test
    void sameStartAndEndGivesSingleNode() {
        assertEquals(List.of(3), Roads.bfsRoute(TestMaps.street(), 3, 3));
    }

    @Test
    void sameLengthAsDijkstraOnRandomRoutes() {
        CityMap map = TestMaps.defaultCity();
        Random random = new Random(42);
        for (int i = 0; i < RANDOM_ROUTES; i++) {
            int from = random.nextInt(map.nodeCount());
            int to = random.nextInt(map.nodeCount());
            List<Integer> bfs = Roads.bfsRoute(map, from, to);
            assertEquals(Roads.dijkstraRoute(map, from, to).size(), bfs.size(), from + " -> " + to);
            assertEquals(from, (int) bfs.getFirst());
            assertEquals(to, (int) bfs.getLast());
            for (int k = 1; k < bfs.size(); k++) {
                assertTrue(map.areAdjacent(bfs.get(k - 1), bfs.get(k)), "pas un tronçon");
            }
        }
    }
}
