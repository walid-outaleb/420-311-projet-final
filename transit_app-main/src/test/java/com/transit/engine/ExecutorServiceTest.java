package com.transit.engine;

import com.transit.agent.VehicleView;
import com.transit.model.CityMap;
import com.transit.model.TestMaps;
import com.transit.settings.Settings;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutorServiceTest {

    @Test
    void simulationRunsSafelyWithOneToEightWorkerThreads() {
        CityMap map = TestMaps.defaultCity();
        Settings base = Settings.defaults();
        for (int threads : new int[]{1, 2, 4, 8}) {
            Settings settings = new Settings(base.seed(), base.city(), base.fleet(), base.customers(),
                    base.fares(), base.ticksPerSecond(), threads);
            try (Simulation sim = new Simulation(map, settings)) {
                for (int i = 0; i < 600; i++) {
                    sim.tick();
                    for (VehicleView v : sim.snapshot().vehicles()) {
                        assertTrue(v.passengers() <= v.capacity(),
                                "overfilled with " + threads + " threads: " + v.id());
                    }
                }
                Snapshot.Stats stats = sim.snapshot().stats();
                assertEquals(stats.spawned(), stats.waiting() + stats.inTransit() + stats.delivered());
            }
        }
    }
}
