package com.transit.engine;

import com.transit.agent.Customer;
import com.transit.agent.Uber;
import com.transit.model.CityMap;
import com.transit.model.Node;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Dispatcher central d'appariement glouton entre Uber libres et clients en attente (Q12).
 *
 * <p>S'exécute sur le thread unique du moteur juste avant la phase de conduite des Uber :
 * place les paires {@code (Uber, client)} dans une {@link PriorityQueue} ordonnée par distance
 * croissante et attribue chaque paire la plus courte disponible sans conflit.
 */
public final class Dispatcher {

    /**
     * Plafond de clients candidats examinés par Uber lorsque la file est très longue (évite U × C paires
     * dans les scénarios de stress tout en gardant les k clients les plus proches de chaque Uber).
     */
    private static final int MAX_CANDIDATES_PER_UBER = 25;

    /** Une paire candidate (Uber libre, client en attente) pondérée par la distance à vol d'oiseau. */
    record Pairing(Uber uber, Customer customer, double distance) {
    }

    /**
     * Apparie globalement les Uber libres avec les demandes ouvertes par distance croissante.
     *
     * @return nombre de paires attribuées pendant ce tick
     */
    public int dispatch(CityMap map, List<Uber> ubers, List<Customer> openRequests) {
        if (openRequests.isEmpty()) {
            return 0;
        }
        PriorityQueue<Pairing> queue = new PriorityQueue<>(
                Comparator.comparingDouble(Pairing::distance)
                        .thenComparingInt(p -> p.customer().id()));

        for (Uber uber : ubers) {
            if (!uber.isFree()) {
                continue;
            }
            Node uberPos = map.node(uber.targetNode());
            if (openRequests.size() <= MAX_CANDIDATES_PER_UBER) {
                for (Customer c : openRequests) {
                    double dist = uberPos.distanceTo(map.node(c.currentRide().from()));
                    queue.offer(new Pairing(uber, c, dist));
                }
            } else {
                // Garde les MAX_CANDIDATES_PER_UBER clients les plus proches pour cet Uber
                openRequests.stream()
                        .map(c -> new Pairing(uber, c, uberPos.distanceTo(map.node(c.currentRide().from()))))
                        .sorted(Comparator.comparingDouble(Pairing::distance))
                        .limit(MAX_CANDIDATES_PER_UBER)
                        .forEach(queue::offer);
            }
        }

        Set<Uber> assignedUbers = new HashSet<>();
        Set<Customer> assignedCustomers = new HashSet<>();
        int matched = 0;
        while (!queue.isEmpty()) {
            Pairing best = queue.poll();
            if (assignedUbers.contains(best.uber()) || assignedCustomers.contains(best.customer())) {
                continue;
            }
            best.uber().assign(best.customer());
            assignedUbers.add(best.uber());
            assignedCustomers.add(best.customer());
            matched++;
        }
        return matched;
    }
}
