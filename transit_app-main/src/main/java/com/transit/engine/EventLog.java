package com.transit.engine;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Journal des événements (Q11) suivant le patron producteurs multiples / consommateur unique.
 *
 * <p>Les clients publient depuis plusieurs threads dans {@link #pending} ({@link ConcurrentLinkedQueue}),
 * sans {@code synchronized}. En phase de bilan, le thread du moteur appelle {@link #drain()} pour vider
 * la file et conserver uniquement les {@value #MAX_RECENT} derniers événements dans {@link #recent}
 * (le plus récent en tête).
 */
public final class EventLog {

    /** Nombre maximal d'événements conservés pour l'affichage. */
    public static final int MAX_RECENT = 10;

    private final ConcurrentLinkedQueue<Event> pending = new ConcurrentLinkedQueue<>();
    /** Manipulée uniquement par le thread du moteur dans {@link #drain()} : pas besoin de synchronisation. */
    private final Deque<Event> recent = new ArrayDeque<>(MAX_RECENT + 1);
    private long totalDrained;

    /** Publie un événement depuis n'importe quel thread (non bloquant). */
    public void publish(Event event) {
        if (event != null) {
            pending.offer(event);
        }
    }

    /**
     * Vide la file concurrente et met à jour la fenêtre des {@value #MAX_RECENT} derniers événements,
     * du plus récent au plus ancien. Appelé uniquement sur le thread du moteur.
     *
     * @return nombre d'événements drainés lors de cet appel
     */
    public long drain() {
        long count = 0;
        Event event;
        while ((event = pending.poll()) != null) {
            recent.addFirst(event);
            if (recent.size() > MAX_RECENT) {
                recent.removeLast();
            }
            count++;
        }
        totalDrained += count;
        return count;
    }

    /** Copie immuable des derniers événements, le plus récent en premier. */
    public List<Event> recent() {
        return List.copyOf(recent);
    }

    /** Nombre total d'événements déjà drainés (utile pour les tests de concurrence). */
    public long totalDrained() {
        return totalDrained;
    }
}
