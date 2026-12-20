package com.transit.trip;

import com.transit.model.CityMap;
import com.transit.model.TestMaps;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Q10 : BFS et zone desservie. */
class ServiceAreaTest {

    @Test
    void distancesOnStreetFromNodeZero() {
        int[] distance = ServiceArea.distancesFrom(TestMaps.street(), 0);
        assertEquals(0, distance[0]);
        assertEquals(1, distance[1]);
        assertEquals(2, distance[2]);
        assertEquals(3, distance[3]);
        assertEquals(3, distance[4]);
    }

    @Test
    void radiusZeroContainsOnlyTheStart() {
        assertEquals(Set.of(0), ServiceArea.around(TestMaps.street(), 0, 0).intersections());
    }

    @Test
    void zoneCountsIntersectionsOnly() {
        // À 2 tronçons de 0 : les nœuds 0, 1, 2, mais 1 est un point de route
        assertEquals(Set.of(0, 2), ServiceArea.around(TestMaps.street(), 0, 2).intersections());
        assertEquals(Set.of(0, 2, 3, 4), ServiceArea.around(TestMaps.street(), 0, 3).intersections());
    }

    @Test
    void busiestStopIsTheTransferStop() {
        assertEquals(2, ServiceArea.busiestStop(TestMaps.cross()));
    }

    @Test
    void everyNodeOfTheDefaultCityIsReached() {
        CityMap map = TestMaps.defaultCity();
        int[] distance = ServiceArea.distancesFrom(map, ServiceArea.busiestStop(map));
        for (int d : distance) {
            assertTrue(d >= 0, "nœud non atteint : la ville est connexe");
        }
    }
}
