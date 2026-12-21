package com.transit.engine;

import com.transit.agent.Bus;
import com.transit.agent.BusStops;
import com.transit.agent.Customer;
import com.transit.agent.Uber;
import com.transit.agent.UberRequests;
import com.transit.metrics.Metrics;
import com.transit.model.BusLine;
import com.transit.model.CityMap;
import com.transit.model.Time;
import com.transit.settings.Settings;
import com.transit.trip.Fares;
import com.transit.trip.Ride;
import com.transit.trip.TripPlanner;
import  com.transit.engine.PatienceEntry;

import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.locks.LockSupport;
import java.util.PriorityQueue;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentLinkedQueue;
/**
 * Le moteur de simulation : possède tous les agents et les fait avancer sur un thread dédié,
 * à un rythme fixe ({@code engine.ticksPerSecond} du scénario en ×1).
 *
 * <p>Chaque tick se déroule en quatre phases :
 * <ol>
 *   <li>les <b>bus</b> avancent, un par un, sur le thread du moteur ;</li>
 *   <li>les <b>Uber</b> agissent <b>en parallèle</b> : les libres se disputent les clients en attente (race n° 2) ;</li>
 *   <li>les <b>clients</b> réagissent <b>en parallèle</b> : montées et descentes se disputent les places
 *       des bus et les compteurs (races n° 1 et 3) ;</li>
 *   <li><b>bilan</b>, de retour sur le thread du moteur : les clients arrivés partent, de nouveaux
 *       apparaissent, et un {@link Snapshot} immuable est publié.</li>
 * </ol>
 *
 * <p>Les autres threads (l'EDT de Swing) ne font que lire le dernier snapshot et basculer les
 * commandes volatiles (vitesse, pause, heure de pointe).
 */
public final class Simulation implements Runnable {

    /** Si le moteur prend plus de retard que ça, il arrête d'essayer de rattraper. */
    private static final long MAX_LAG_NANOS = 250_000_000L;

    private final List<Bus> buses = new ArrayList<>();
    private final List<Uber> ubers = new ArrayList<>();
    private final List<Customer> customers = new ArrayList<>();
    private final BusStops busStops = new BusStops();
    private final Metrics metrics = new Metrics();
    private final UberRequests uberRequests = new UberRequests();
    private final Dispatcher dispatcher = new Dispatcher();
    private final EventLog eventLog = new EventLog();
    private final CustomerSpawner spawner;

    private final CityMap map;
    private final Uber.DispatchMode dispatchMode;
    private final long seed;
    private final int ticksPerSecond;
    private final Fares fares;
    private long tick;
    private int nextCustomerId;
    private volatile int speed = 1;
    private volatile boolean paused;
    private volatile Snapshot snapshot;
    private static final int RECENT_EVENTS_LIMIT = 10;
    private final ConcurrentLinkedQueue<String> eventQueue = new ConcurrentLinkedQueue<>();
    private volatile List<String> recentEvents = List.of();
    private final long patienceTicks;

    public Simulation(CityMap map, Settings settings) {
        this.map = map;
        this.seed = settings.seed();
        Random random = new Random(settings.seed());
        this.ticksPerSecond = settings.ticksPerSecond();
        this.fares = Fares.of(settings.fares());
        this.patienceTicks = (long) settings.customers().patienceMinutes() * Time.TICKS_PER_SIM_MINUTE;
        addBuses(map, settings.fleet());
        this.dispatchMode = switch (settings.fleet().uberDispatch()) {
            case "fifo" -> Uber.DispatchMode.FIFO;
            case "dispatcher" -> Uber.DispatchMode.EXTERNAL;
            default -> Uber.DispatchMode.NEAREST;
        };
        List<Integer> intersections = map.intersectionIds();
        for (int i = 1; i <= settings.fleet().ubers(); i++) {
            int start = intersections.get(random.nextInt(intersections.size()));
            ubers.add(new Uber("UBER-" + i, map, start, random, uberRequests, dispatchMode));
        }
        TripPlanner planner = new TripPlanner(map, settings.customers().transferMinutes());
        spawner = new CustomerSpawner(map, planner, random, settings.customers());
        publishSnapshot();
    }

    /** Les bus d'une ligne s'appellent 14A, 14B... et sont répartis également sur l'aller-retour. */
    private void addBuses(CityMap map, Settings.Fleet fleet) {
        for (BusLine line : map.busLines()) {
            for (int i = 0; i < fleet.busesPerLine(); i++) {
                String id = line.number() + String.valueOf((char) ('A' + i));
                buses.add(new Bus(id, line, map, fleet.busCapacity(), (double) i / fleet.busesPerLine()));
            }
        }
    }

    /** Démarre le moteur sur son propre thread (démon). */
    public Thread start() {
        Thread thread = new Thread(this, "simulation-engine");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    @Override
    public void run() {
        long nextTick = System.nanoTime();
        while (!Thread.currentThread().isInterrupted()) {
            if (!paused) {
                tick();
            }
            nextTick += tickPeriodNanos();
            long wait = nextTick - System.nanoTime();
            if (wait > 0) {
                LockSupport.parkNanos(wait);
            } else if (-wait > MAX_LAG_NANOS) {
                nextTick = System.nanoTime(); // trop de retard : on abandonne l'arriéré plutôt que de s'emballer
            }
        }
    }
    // TODO FAIT Q8 (★★) : METHODE POUR RETIRE ET  RECUPERER LE CLIENT

    private final PriorityQueue<PatienceEntry> patienceQueue =
            new PriorityQueue<>(Comparator.comparingLong(PatienceEntry::deadTick));

    public void scheduleCustomerPatience(Customer customer, long spawnTick, long patienceTicks) {
        patienceQueue.offer(new PatienceEntry(spawnTick + patienceTicks, customer));
    }
    public long expireDueCustomers(long currentTick) {
        long expiredThisTick = 0;
        while (!patienceQueue.isEmpty() && patienceQueue.peek().deadTick() <= currentTick) {
            PatienceEntry entry = patienceQueue.poll();
            Customer customer = entry.customer();
            if (customer.tryGiveUpIfWaiting()) {
                metrics.recordAbandonment();
                expiredThisTick++;
            }
        }
        customers.removeIf(c -> c.state() == Customer.State.GAVE_UP);
        return expiredThisTick;
    }

    // TODO  FAIT Q11 (★★★) : vider le journal des événements (ConcurrentLinkedQueue) et garder les 10 derniers — voir docs/QUESTIONS.md
    public void recordEvent(String event) {
        eventQueue.offer(event);
    }
    private List<String> drainRecentEvents(List<String> previous) {
        Deque<String> window = new ArrayDeque<>(previous);
        String event;
        while ((event = eventQueue.poll()) != null) {
            if (window.size() == RECENT_EVENTS_LIMIT) {
                window.pollFirst();
            }
            if (event != null) {
                window.addLast(event);
            }
        }
        return List.copyOf(window);
    }
    public List<String> recentEvents() {
        return recentEvents;
    }

    /** Fait avancer le monde d'un tick. Thread du moteur seulement (ou tests). */
    public void tick() {
        tick++;

        // 1. Bus (un par un)
        for (Bus bus : buses) {
            bus.update(tick);
        }
        busStops.refresh(buses);

        // 2. Uber (en parallèle) : attribution centrale (Q12) ou libre concurrence (nearest / fifo)
        // FAIT Q12 (★★★) : un dispatcher central qui apparie Uber et clients (PriorityQueue de paires) — voir docs/QUESTIONS.md
        uberRequests.refresh(customers);
        if (dispatchMode == Uber.DispatchMode.EXTERNAL) {
            dispatcher.dispatch(map, ubers, uberRequests.open());
        }
        ubers.parallelStream().forEach(u -> u.update(tick));

        // 3. Clients (en parallèle), en deux temps : tout le monde descend, puis tout le monde monte.
        //    parallelStream() ne rend la main qu'une fois tous les clients traités.
        // TODO Q13 (★★★) : remplacer parallelStream par un ExecutorService (invokeAll) — voir docs/QUESTIONS.md
        customers.parallelStream().forEach(c -> c.getOffIfArrived(tick));
        customers.parallelStream().forEach(c -> c.boardIfPossible(tick));

        // 4. Bilan (un par un)
        // FAIT Q8 (★★) : retirer les clients qui abandonnent, avec une PriorityQueue triée par échéance — voir docs/QUESTIONS.md
        expireDueCustomers(tick);

        // FAIT Q11 (★★★) : vider le journal des événements (ConcurrentLinkedQueue) et garder les 10 derniers — voir docs/QUESTIONS.md
        eventLog.drain();
        recentEvents = drainRecentEvents(recentEvents);
        customers.removeIf(c -> c.state() == Customer.State.ARRIVED);
        for (List<Ride> trip : spawner.nextTrips()) {
            Customer customer = new Customer(nextCustomerId++, trip, tick, busStops, metrics, fares,
                    (t, msg) -> eventLog.publish(new Event(t, msg)));
            customers.add(customer);
            scheduleCustomerPatience(customer, tick, patienceTicks);
            metrics.recordSpawn();
        }
        publishSnapshot();

    }

    private void publishSnapshot() {
        snapshot = Snapshot.capture(tick, buses, ubers, customers, metrics, eventLog.recent(), tickPeriodNanos());
    }

    public long seed() {
        return seed;
    }

    private long tickPeriodNanos() {
        return 1_000_000_000L / ((long) ticksPerSecond * speed);
    }

    public Snapshot snapshot() {
        return snapshot;
    }

    public Fares fares() {
        return fares;
    }

    /** Ticks par seconde en ×1. */
    public int ticksPerSecond() {
        return ticksPerSecond;
    }

    public int speed() {
        return speed;
    }

    /** Facteur d'avance rapide : multiplie les ticks par seconde ; le comportement simulé ne change pas. */
    public void setSpeed(int speed) {
        if (speed < 1) {
            throw new IllegalArgumentException("speed must be >= 1");
        }
        this.speed = speed;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public CustomerSpawner spawner() {
        return spawner;
    }

    public Metrics metrics() {
        return metrics;
    }

    public List<Customer> customers() {
        return List.copyOf(customers);
    }

    public List<Bus> buses() {
        return List.copyOf(buses);
    }

    public List<Uber> ubers() {
        return List.copyOf(ubers);
    }
}
