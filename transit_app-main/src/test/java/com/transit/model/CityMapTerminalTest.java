package com.transit.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CityMapTerminalsTest {

    @Test
    void terminalsContainsFirstAndLastNodeOfBusLine() {
        Node neoud1 = new Node(0, 0.0, 0.0, Node.Type.INTERSECTION);
        Node neoud2= new Node(1, 50.0, 0.0, Node.Type.INTERSECTION);
        Node neoud3 = new Node(2, 100.0, 0.0, Node.Type.INTERSECTION);
        Edge edge1 = new Edge(0, 1 );
        Edge edge2  = new Edge(1, 2);
        BusLine line = new BusLine(14, List.of(0, 1, 2));

        CityMap map = new CityMap(400, 300, List.of(neoud1, neoud2,neoud3), List.of(edge1 , edge2), List.of(line));
        Set<Integer> terminals = map.terminals();

        assertEquals(Set.of(0, 2), terminals);
        assertTrue(map.isStop(1));
    }
}