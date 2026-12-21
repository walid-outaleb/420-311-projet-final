package com.transit.trip;

import com.transit.model.CityMap;
import com.transit.model.TestMaps;
import com.transit.model.Time;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests unitaires du paquetage {@code trip} (Partie D — Walid Outaleb). */
class FaresAndAdjacentStopTest {

    @Test
    void zeroFaresKeepBusAndUberTripsFreeEvenForLongRides() {
        Fares free = new Fares(0, 0, 0);
        assertEquals(0L, free.busTripCents());
        assertEquals(0L, free.uberRideCents(0L));
        assertEquals(0L, free.uberRideCents(25L * Time.TICKS_PER_SIM_MINUTE));
    }

    @Test
    void twoAdjacentStopsOnSameLineProduceASingleBusRide() {
        CityMap cross = TestMaps.cross();
        TripPlanner planner = new TripPlanner(cross, 30);
        List<BusRide> rides = planner.planByBus(2, 3);
        assertEquals(List.of(new BusRide(5, 2, 3)), rides);
    }
}
