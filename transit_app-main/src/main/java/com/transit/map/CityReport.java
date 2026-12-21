package com.transit.map;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Statistiques des lignes de bus calculées directement en SQL sur {@code transit.db} (Q9).
 *
 * <p>Exécuté une seule fois au démarrage, après {@link MapStore#loadOrGenerate}.
 *
 * @param stopsByLine nombre d'arrêts (intersections) par ligne, trié par ordre décroissant
 * @param longestLine la ligne la plus longue en nombre total de nœuds (intersections + points de route)
 */
public record CityReport(List<LineStops> stopsByLine, Optional<LineLength> longestLine) {

    /** Nombre d'arrêts (nœuds de type {@code INTERSECTION}) desservis par une ligne. */
    public record LineStops(int line, int stops) {
    }

    /** Longueur totale d'une ligne en nombre de nœuds (arrêts + points de route). */
    public record LineLength(int line, int nodes) {
    }

    private static final String STOPS_BY_LINE_SQL = """
            SELECT bln.line, COUNT(*) AS stops
            FROM bus_line_nodes bln
            JOIN nodes n ON n.id = bln.node
            WHERE n.type = 'INTERSECTION'
            GROUP BY bln.line
            ORDER BY stops DESC, bln.line ASC
            """;

    private static final String LONGEST_LINE_SQL = """
            SELECT line, COUNT(*) AS nodes
            FROM bus_line_nodes
            GROUP BY line
            ORDER BY nodes DESC, line ASC
            LIMIT 1
            """;

    public CityReport {
        stopsByLine = List.copyOf(stopsByLine);
    }

    /** Interroge {@code dbFile} en SQL et retourne le rapport des lignes de bus. */
    public static CityReport load(Path dbFile) {
        List<LineStops> stops = new ArrayList<>();
        Optional<LineLength> longest = Optional.empty();
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile)) {
            try (PreparedStatement ps = conn.prepareStatement(STOPS_BY_LINE_SQL);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    stops.add(new LineStops(rs.getInt("line"), rs.getInt("stops")));
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(LONGEST_LINE_SQL);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    longest = Optional.of(new LineLength(rs.getInt("line"), rs.getInt("nodes")));
                }
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Impossible d'interroger la ville dans " + dbFile, e);
        }
        return new CityReport(stops, longest);
    }

    /** Résumé court destiné à la console et à la boîte « Vos fonctionnalités ». */
    public String describe() {
        String perLine = stopsByLine.stream()
                .map(s -> "L" + s.line() + "(" + s.stops() + ")")
                .collect(Collectors.joining(", "));
        String longestText = longestLine
                .map(l -> "plus longue : L" + l.line() + " (" + l.nodes() + " nœuds)")
                .orElse("aucune ligne");
        return "SQL arrêts/ligne : " + perLine + " — " + longestText;
    }
}
