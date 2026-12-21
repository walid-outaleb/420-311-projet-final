package com.transit.metrics;

import com.transit.engine.Simulation;
import com.transit.model.TestMaps;
import com.transit.settings.Settings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RunLogTest {

    @Test
    void saveCreatesRunStatsTableAndAppendsOneRowPerCall(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("test-runs.db");
        Simulation simulation = new Simulation(TestMaps.defaultCity(), Settings.defaults());
        for (int i = 0; i < 30; i++) {
            simulation.tick();
        }

        RunLog.save(dbFile, simulation.seed(), simulation.snapshot());
        for (int i = 0; i < 30; i++) {
            simulation.tick();
        }
        RunLog.save(dbFile, simulation.seed(), simulation.snapshot());

        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile);
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*), MIN(simulated_minutes), MAX(simulated_minutes) FROM run_stats")) {
            assertTrue(rs.next());
            assertEquals(2, rs.getInt(1));
            assertEquals(3, rs.getLong(2));
            assertEquals(6, rs.getLong(3));
        }
    }
}
