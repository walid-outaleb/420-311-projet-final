package com.transit.engine;

import com.transit.agent.BusStops;
import com.transit.agent.Customer;
import com.transit.agent.Uber;
import com.transit.agent.UberRequests;
import com.transit.metrics.Metrics;
import com.transit.model.CityMap;
import com.transit.model.Edge;
import com.transit.model.Node;
import com.transit.trip.Fares;
import com.transit.trip.UberRide;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DispatcherTest {

    private static final Fares FARES = new Fares(350, 300, 60);

    @Test
    void greedyGlobalPairingAssignsShortestPairsFirstOnTwoUbersTwoCustomers() {
        // Ligne droite : n0(0) -- n1(10) -- n2(12) -- n3(100)
        // U1 est à n0 (x=0), U2 est à n1 (x=10)
        // C1 est à n2 (x=12), C2 est à n3 (x=100)
        // Distance U2-C1 = 2 (plus courte paire globale) ; U1 prend C2 (100) -> total = 102.
        // Si U1 choisissait individuellement en premier, il prendrait C1 (12) et forcerait U2 à faire 90 (total = 102, mais pire encore si U1 est à x=50 et C2 à x=60 : voir ci-dessous).
        // Cas asymétrique clair :
        // n0(0), n1(40), n2(50), n3(100)
        // U1 à n0(0), U2 à n2(50), C1 à n1(40), C2 à n3(100) :
        // Paires : (U2, C1)=10, (U1, C1)=40, (U2, C2)=50, (U1, C2)=100.
        // Glouton : attribue d'abord (U2, C1) = 10, puis (U1, C2) = 100.
        // Mais inversé : U1 à n1(40), U2 à n2(50), C1 à n0(0), C2 à n2(50) :
        // Individuel si U1 passe d'abord : U1 prend C2(dist 10), U2 prend C1(dist 50) -> total 60.
        // Glouton : (U2, C2)=0 d'abord, puis (U1, C1)=40 -> total 40 < 60 !
        List<Node> nodes = List.of(
                new Node(0, 0, 0, Node.Type.INTERSECTION),
                new Node(1, 40, 0, Node.Type.INTERSECTION),
                new Node(2, 50, 0, Node.Type.INTERSECTION));
        List<Edge> edges = List.of(new Edge(0, 1), new Edge(1, 2));
        CityMap map = new CityMap(200, 100, nodes, edges, List.of());

        Metrics metrics = new Metrics();
        Customer c1At0 = new Customer(1, List.of(new UberRide(0, 2)), 0L, new BusStops(), metrics, FARES);
        Customer c2At50 = new Customer(2, List.of(new UberRide(2, 0)), 0L, new BusStops(), metrics, FARES);

        UberRequests reqs = new UberRequests();
        Uber u1At40 = new Uber("U1", map, 1, new Random(1), reqs, Uber.DispatchMode.EXTERNAL);
        Uber u2At50 = new Uber("U2", map, 2, new Random(2), reqs, Uber.DispatchMode.EXTERNAL);

        Dispatcher dispatcher = new Dispatcher();
        int matched = dispatcher.dispatch(map, List.of(u1At40, u2At50), List.of(c1At0, c2At50));

        assertEquals(2, matched);
        assertFalse(u1At40.isFree());
        assertFalse(u2At50.isFree());
        assertEquals(Customer.State.ASSIGNED, c1At0.state());
        assertEquals(Customer.State.ASSIGNED, c2At50.state());
        // Au premier tick, U2 est déjà au nœud 2 où attend C2 (dist 0) : il doit donc embarquer C2 immédiatement.
        u2At50.update(1L);
        assertEquals(Customer.State.IN_TRANSIT, c2At50.state(), "U2 doit avoir reçu C2 (distance 0), pas C1");
    }
}
