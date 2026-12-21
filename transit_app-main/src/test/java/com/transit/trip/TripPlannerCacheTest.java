package com.transit.trip;

import com.transit.model.CityMap;
import com.transit.model.TestMaps;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TripPlannerCacheTest {

    @Test
    void repeatedQueriesReturnCachedImmutableRouteWithoutRerunningDijkstra() {
        CityMap cross = TestMaps.cross();
        TripPlanner planner = new TripPlanner(cross, 5);

        List<BusRide> first = planner.planByBus(0, 6);
        List<BusRide> second = planner.planByBus(0, 6);

        assertEquals(List.of(new BusRide(5, 0, 2), new BusRide(7, 2, 6)), first);
        assertSame(first, second, "le second appel doit renvoyer l'itinéraire mémorisé");
        assertEquals(1, planner.dijkstraCalls(), "Dijkstra ne doit être appelé qu'une seule fois");
        assertEquals(1, planner.cacheSize());
        assertThrows(UnsupportedOperationException.class, () -> first.add(new BusRide(5, 0, 1)),
                "la liste retournée par le cache doit rester immuable");
    }

    @Test
    void sameOriginAndDestinationDoesNotPolluteCache() {
        TripPlanner planner = new TripPlanner(TestMaps.cross(), 5);
        assertEquals(List.of(), planner.planByBus(2, 2));
        assertEquals(0, planner.dijkstraCalls());
        assertEquals(0, planner.cacheSize());
    }
}
