package com.transit.agent;

import com.transit.trip.UberRide;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

/**
 * Les clients qui attendent un Uber pendant ce tick et que personne n'a encore réservés.
 *
 * <p>Reconstruit par le thread du moteur avant la phase parallèle des Uber, puis seulement lu. Plusieurs
 * Uber peuvent voir le même client : {@link Customer#tryClaim()} décide qui l'obtient.
 *
 * <p>Stratégie FIFO (Q6) : maintient une {@link ArrayDeque} ordonnée par {@link Customer#waitingSince()}
 * croissant (puis {@link Customer#id()} pour le déterminisme) afin de servir les plus anciens en premier.
 */
public final class UberRequests {

    private List<Customer> open = List.of();
    private final Deque<Customer> fifoQueue = new ArrayDeque<>();

    // FAIT Q6 (★★) : stratégie « premier arrivé, premier servi » avec une file (ArrayDeque) — voir docs/QUESTIONS.md
    public void refresh(List<Customer> customers) {
        List<Customer> requests = new ArrayList<>();
        for (Customer c : customers) {
            if (c.state() == Customer.State.WAITING && c.currentRide() instanceof UberRide) {
                requests.add(c);
            }
        }
        open = requests;

        // Reconstruit la file FIFO dans l'ordre d'arrivée (waitingSince, puis id)
        List<Customer> ordered = new ArrayList<>(requests);
        ordered.sort(Comparator.comparingLong(Customer::waitingSince).thenComparingInt(Customer::id));
        fifoQueue.clear();
        for (Customer c : ordered) {
            fifoQueue.addLast(c);
        }
    }

    public List<Customer> open() {
        return open;
    }

    /** File FIFO en lecture seule pendant la phase parallèle des Uber (Q6). */
    public Iterable<Customer> fifoOrder() {
        return fifoQueue;
    }

    /** Premier client en attente dans la file FIFO, ou {@code null} si la file est vide. */
    public Customer peekFirst() {
        return fifoQueue.peekFirst();
    }

    /** Retire et renvoie le premier client de la file FIFO (usage mono-thread ou tests). */
    public Customer pollFirst() {
        return fifoQueue.pollFirst();
    }
}
