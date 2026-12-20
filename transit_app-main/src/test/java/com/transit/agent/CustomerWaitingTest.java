package com.transit.agent;

import com.transit.metrics.Metrics;
import com.transit.trip.BusRide;
import com.transit.trip.Fares;
import com.transit.trip.Ride;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CustomerWaitingTest {

    @Test
    void customerWithEmptyTripStaysWaitingWhenGiveUpNotTriggered() {
        Metrics metrics = new Metrics();
        Ride ride =  new BusRide(2,1,5);
        Fares fares = new Fares(350, 300, 60);
        Customer customer = new Customer(1, List.of(ride), 0L, new BusStops(), metrics, fares);

        assertEquals(Customer.State.WAITING, customer.state());
        assertFalse(customer.state() == Customer.State.GAVE_UP);
    }
}