package com.transit.engine;

import com.transit.agent.Customer;
import com.transit.metrics.Metrics;
import com.transit.model.CityMap;
import com.transit.model.TestMaps;
import com.transit.model.Time;
import com.transit.settings.Scenarios;
import com.transit.settings.Settings;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests de concurrence (Q1, Q11) et de non-régression pour le bug d'unité de patience (Q8)
 * et le catalogue de scénarios (Partie D — Walid Outaleb).
 */
class ConcurrencyAndPatienceRegressionTest {

    @Test
    void longestWaitNeverLosesTheMaximumUnderConcurrentLoad() throws Exception {
        Metrics metrics = new Metrics();
        int threads = 8;
        int iterations = 50_000;
        long expectedMax = 999_999L;
        CountDownLatch gate = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (int t = 0; t < threads; t++) {
                final int tid = t;
                pool.submit(() -> {
                    Random rng = new Random(100L + tid);
                    gate.await();
                    for (int i = 0; i < iterations; i++) {
                        long wait = (tid == 3 && i == iterations / 2) ? expectedMax : rng.nextInt(50_000);
                        metrics.recordBoarding(wait);
                    }
                    return null;
                });
            }
            gate.countDown();
        }
        assertEquals(expectedMax, metrics.longestWaitTicks());
        assertEquals(Time.ticksToMinutes(expectedMax), metrics.longestWaitMinutes(), 1e-6);
    }

    @Test
    void eventLogLosesNoEventsUnderConcurrentPublishAndKeepsLastTen() throws Exception {
        EventLog log = new EventLog();
        int threads = 8;
        int perThread = 10_000;
        CountDownLatch gate = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            for (int t = 0; t < threads; t++) {
                final int tid = t;
                pool.submit(() -> {
                    gate.await();
                    for (int i = 0; i < perThread; i++) {
                        log.publish(new Event(i, "T" + tid + "-" + i));
                    }
                    return null;
                });
            }
            gate.countDown();
        }
        long drained = log.drain();
        assertEquals((long) threads * perThread, drained);
        assertEquals((long) threads * perThread, log.totalDrained());
        assertEquals(EventLog.MAX_RECENT, log.recent().size());
    }

    @Test
    void patienceExpirationUsesSimulatedMinutesNotRealTicksPerSecond() {
        CityMap map = TestMaps.defaultCity();
        Settings base = Settings.defaults();
        Settings.Customers shortPatience = new Settings.Customers(
                base.customers().perMinute(), base.customers().spawnEveryTicks(),
                base.customers().rushHourFactor(), base.customers().terminusShare(),
                base.customers().offNetworkShare(), base.customers().transferMinutes(),
                10); // 10 minutes simulées = 100 ticks quelle que soit la cadence engine.ticksPerSecond
        Settings.Fleet tinyBus = new Settings.Fleet(1, 1, 0, "nearest");

        Settings slowEngine = new Settings(base.seed(), base.city(), tinyBus, shortPatience, base.fares(), 20, 2);
        Settings fastEngine = new Settings(base.seed(), base.city(), tinyBus, shortPatience, base.fares(), 100, 2);

        try (Simulation simSlow = new Simulation(map, slowEngine);
             Simulation simFast = new Simulation(map, fastEngine)) {
            for (int i = 0; i < 300; i++) {
                simSlow.tick();
                simFast.tick();
            }
            assertTrue(simSlow.metrics().abandonedCount() > 0,
                    "avec patience=10 min (100 ticks) et bus de 1 place, des clients doivent abandonner en 300 ticks");
            assertTrue(simFast.metrics().abandonedCount() > 0,
                    "changer engine.ticksPerSecond ne doit pas repousser l'échéance de patience");
            assertEquals(simSlow.metrics().abandonedCount(), simFast.metrics().abandonedCount(),
                    "l'échéance en temps simulé doit être identique quel que soit ticksPerSecond");
        }
        // Non-régression catalogue : le scénario d'équipe se charge correctement
        Settings teamScenario = Scenarios.load("deuxBus-quatreUber-deuxLineBus");
        assertEquals(20, teamScenario.fleet().busCapacity());
        assertEquals(4, teamScenario.fleet().ubers());
    }
}
