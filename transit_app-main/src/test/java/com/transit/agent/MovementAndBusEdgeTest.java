package com.transit.agent;

import com.transit.metrics.Metrics;
import com.transit.model.CityMap;
import com.transit.model.TestMaps;
import com.transit.trip.BusRide;
import com.transit.trip.Fares;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests unitaires du paquetage {@code agent} (Partie D — Walid Outaleb). */
class MovementAndBusEdgeTest {

    @Test
    void idleMovementPreviousPositionEqualsCurrentPosition() {
        CityMap map = TestMaps.street();
        Movement movement = new Movement(map, 2);
        assertTrue(movement.isIdle());
        assertEquals(map.node(2).x(), movement.previousX());
        assertEquals(map.node(2).y(), movement.previousY());
        assertEquals(movement.x(), movement.previousX());
        assertEquals(movement.y(), movement.previousY());
    }

    @Test
    void busOnRoadPointIsNotAtAStopAndCustomerWithNoMatchingBusStaysWaiting() {
        CityMap map = TestMaps.street();
        Bus bus = new Bus("5A", map.busLines().getFirst(), map, 5, 0.0);
        boolean sawRoadPoint = false;
        for (long tick = 1; tick <= 60; tick++) {
            bus.update(tick);
            if (bus.currentNode() == 1) { // nœud 1 est un ROAD_POINT sur TestMaps.street()
                sawRoadPoint = true;
                assertFalse(bus.isAtStop(), "un point de route ne doit jamais être traité comme un arrêt");
            }
        }
        assertTrue(sawRoadPoint, "le bus doit traverser le point de route 1");

        // Cas limite : un client qui attend une ligne inexistante (99) reste WAITING indéfiniment
        BusStops stops = new BusStops();
        Customer stranded = new Customer(1, List.of(new BusRide(99, 0, 3)), 0L,
                stops, new Metrics(), new Fares(350, 300, 60));
        stops.refresh(List.of(bus));
        stranded.update(1L);
        assertEquals(Customer.State.WAITING, stranded.state());
    }
}
