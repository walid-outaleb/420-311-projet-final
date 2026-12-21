package com.transit.agent;

import com.transit.metrics.Metrics;
import com.transit.model.CityMap;
import com.transit.model.TestMaps;
import com.transit.trip.Fares;
import com.transit.trip.UberRide;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UberFifoDispatchTest {

    private static final Fares FARES = new Fares(350, 300, 60);

    @Test
    void fifoServesThreeCustomersInExactArrivalOrderRegardlessOfDistance() {
        CityMap map = TestMaps.street();
        Metrics metrics = new Metrics();
        // L'Uber démarre au nœud 3 : c3 (au nœud 3) est le plus proche, mais c1 (au nœud 0) attend depuis plus longtemps.
        Customer c1 = new Customer(1, List.of(new UberRide(0, 2)), 10L, new BusStops(), metrics, FARES);
        Customer c2 = new Customer(2, List.of(new UberRide(4, 2)), 20L, new BusStops(), metrics, FARES);
        Customer c3 = new Customer(3, List.of(new UberRide(3, 2)), 30L, new BusStops(), metrics, FARES);
        List<Customer> all = List.of(c3, c1, c2); // ordre mélangé volontairement

        UberRequests requests = new UberRequests();
        Uber uber = new Uber("U-FIFO", map, 3, new Random(1), requests, Uber.DispatchMode.FIFO);

        List<Integer> claimedOrder = new ArrayList<>();
        for (long tick = 31; tick <= 600 && claimedOrder.size() < 3; tick++) {
            requests.refresh(all);
            uber.update(tick);
            for (Customer c : all) {
                if (c.state() != Customer.State.WAITING && !claimedOrder.contains(c.id())) {
                    claimedOrder.add(c.id());
                }
            }
        }
        assertEquals(List.of(1, 2, 3), claimedOrder, "en FIFO, les clients doivent être servis par ordre d'arrivée");
    }
}
