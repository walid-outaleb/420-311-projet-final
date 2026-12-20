package com.transit.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Q5 : portrait du graphe, comparé au calcul à la main sur la rue de {@link TestMaps#street()}. */
class GraphPortraitTest {

    @Test
    void streetMatchesHandCount() {
        // Intersections 0, 2, 3, 4 : degrés 1, 3, 1, 1 (le point de route 1 est ignoré)
        CityMap.GraphPortrait portrait = TestMaps.street().portrait();
        assertEquals(4, portrait.intersections());
        assertEquals(1.5, portrait.averageDegree(), 1e-9);
        assertEquals(2, portrait.mostConnectedId());
        assertEquals(3, portrait.maxDegree());
        assertEquals(3, portrait.deadEnds());
    }

    @Test
    void crossHasOneHubOfDegreeFour() {
        // Intersections 0, 2, 3, 4, 5, 6 : degrés 1, 4, 1, 2, 1, 1
        CityMap.GraphPortrait portrait = TestMaps.cross().portrait();
        assertEquals(2, portrait.mostConnectedId());
        assertEquals(4, portrait.maxDegree());
        assertEquals(4, portrait.deadEnds());
        assertEquals(10.0 / 6, portrait.averageDegree(), 1e-9);
    }

    @Test
    void defaultCityIsPlausible() {
        CityMap.GraphPortrait portrait = TestMaps.defaultCity().portrait();
        assertTrue(portrait.averageDegree() >= 1, "degré moyen " + portrait.averageDegree());
        assertTrue(portrait.maxDegree() >= portrait.averageDegree());
    }
}
