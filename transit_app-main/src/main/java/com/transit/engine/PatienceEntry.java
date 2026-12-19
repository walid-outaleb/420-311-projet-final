package com.transit.engine;
import com.transit.agent.Customer;
public record PatienceEntry(long deadTick, Customer customer) {

}
