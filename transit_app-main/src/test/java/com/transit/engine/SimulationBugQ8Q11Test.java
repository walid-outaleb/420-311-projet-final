package com.transit.engine;

import com.transit.agent.Customer;
import com.transit.model.BusLine;
import com.transit.model.CityMap;
import com.transit.model.Edge;
import com.transit.model.Node;
import com.transit.settings.Settings;
import com.transit.trip.UberRide;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulationBugQ8Q11Test {

    @Test
    void expireDueCustomersMarksWaitingCustomerAsGaveUpAndRemovesOnlyExpiredOnes() throws Exception {
        Settings settings = Settings.defaults();
        CityMap map = minimalMap();
        Simulation simulation = new Simulation(map, settings);

        Customer waitingCustomer = new Customer(
                1,
                List.of(new UberRide(0, 1)),
                0L,
                null,
                simulation.metrics(),
                simulation.fares()
        );
        Customer arrivedCustomer = new Customer(
                2,
                List.of(new UberRide(0, 1)),
                0L,
                null,
                simulation.metrics(),
                simulation.fares()
        );

        Field customersField = Simulation.class.getDeclaredField("customers");
        customersField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<Customer> customers = (List<Customer>) customersField.get(simulation);
        customers.add(waitingCustomer);
        customers.add(arrivedCustomer);

        Field stateField = Customer.class.getDeclaredField("state");
        stateField.setAccessible(true);
        @SuppressWarnings("unchecked")
        AtomicReference<Customer.State> arrivedState =
                (AtomicReference<Customer.State>) stateField.get(arrivedCustomer);
        arrivedState.set(Customer.State.ARRIVED);

        simulation.scheduleCustomerPatience(waitingCustomer, 0L, 5L);

        assertEquals(0L, simulation.expireDueCustomers(4L));
        assertEquals(Customer.State.WAITING, waitingCustomer.state());

        long expired = simulation.expireDueCustomers(5L);
        assertEquals(1L, expired);
        assertEquals(1L, simulation.metrics().abandonedCount());
        assertEquals(Customer.State.GAVE_UP, waitingCustomer.state());
        assertFalse(customers.contains(waitingCustomer));

        assertTrue(customers.contains(arrivedCustomer),
                "expireDueCustomers ne doit pas supprimer les clients ARRIVED");
    }

    @Test
    void recordEventKeepsSlidingWindowOfTenMostRecentEventsAcrossQuietTicks() {
        Settings settings = Settings.defaults();
        CityMap map = minimalMap();
        Simulation simulation = new Simulation(map, settings);

        for (int i = 1; i <= 12; i++) {
            simulation.recordEvent("EVT-" + i);
        }

        simulation.tick();
        List<String> afterBurst = simulation.recentEvents();
        assertEquals(10, afterBurst.size());
        assertEquals("EVT-3", afterBurst.get(0));
        assertEquals("EVT-12", afterBurst.get(9));

        simulation.tick();
        assertEquals(afterBurst, simulation.recentEvents());
    }

    private static CityMap minimalMap() {
        Node n0 = new Node(0, 0.0, 0.0, Node.Type.INTERSECTION);
        Node n1 = new Node(1, 100.0, 0.0, Node.Type.INTERSECTION);
        List<Node> nodes = List.of(n0, n1);
        List<Edge> edges = List.of(new Edge(0, 1));
        List<BusLine> lines = List.of();
        return new CityMap(800, 600, nodes, edges, lines);
    }
}
