package com.transit.metrics;

import com.transit.engine.Snapshot;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;

/**
 * Enregistre un résumé d'une séance de simulation dans SQLite (Q4).
 *
 * <p>Appelé « à froid » sur clic utilisateur dans le tableau de bord, jamais depuis la boucle de simulation.
 */
public final class RunLog {

    private static final String CREATE_TABLE_SQL = """
            CREATE TABLE IF NOT EXISTS run_stats (
                id                INTEGER PRIMARY KEY AUTOINCREMENT,
                saved_at          TEXT    NOT NULL,
                seed              INTEGER NOT NULL,
                simulated_minutes INTEGER NOT NULL,
                delivered         INTEGER NOT NULL,
                average_wait      REAL    NOT NULL,
                revenue_cents     INTEGER NOT NULL
            )
            """;

    private static final String INSERT_SQL = """
            INSERT INTO run_stats (saved_at, seed, simulated_minutes, delivered, average_wait, revenue_cents)
            VALUES (?, ?, ?, ?, ?, ?)
            """;

    private RunLog() {
    }

    /**
     * Crée la table {@code run_stats} si nécessaire et insère une ligne pour l'état courant du snapshot.
     *
     * @param dbFile   fichier SQLite cible (ex. {@code transit.db})
     * @param seed     graine du scénario
     * @param snapshot snapshot immuable à enregistrer
     */
    public static void save(Path dbFile, long seed, Snapshot snapshot) {
        Snapshot.Stats stats = snapshot.stats();
        long revenueCents = stats.busRevenueCents() + stats.uberRevenueCents();
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile)) {
            try (Statement st = conn.createStatement()) {
                st.execute(CREATE_TABLE_SQL);
            }
            try (PreparedStatement ps = conn.prepareStatement(INSERT_SQL)) {
                ps.setString(1, LocalDateTime.now().toString());
                ps.setLong(2, seed);
                ps.setLong(3, snapshot.simulatedMinutes());
                ps.setLong(4, stats.delivered());
                ps.setDouble(5, stats.averageWaitMinutes());
                ps.setLong(6, revenueCents);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Impossible d'enregistrer la séance dans " + dbFile, e);
        }
    }
}
