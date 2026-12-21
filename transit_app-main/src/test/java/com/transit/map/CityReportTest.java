package com.transit.map;

import com.transit.model.BusLine;
import com.transit.model.CityMap;
import com.transit.model.TestMaps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CityReportTest {

    @Test
    void countsStopsAndFindsLongestLineInSqlOnCrossMap(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("cross.db");
        CityMap cross = TestMaps.cross();
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile)) {
            MapStore.save(conn, cross, "test-cross");
        }

        CityReport report = CityReport.load(dbFile);
        assertEquals(cross.busLines().size(), report.stopsByLine().size());

        Map<Integer, Integer> byLine = report.stopsByLine().stream()
                .collect(Collectors.toMap(CityReport.LineStops::line, CityReport.LineStops::stops));
        assertEquals(3, byLine.get(5));
        assertEquals(4, byLine.get(7));
        // Trié par nombre d'arrêts décroissant : ligne 7 avant ligne 5
        assertEquals(7, report.stopsByLine().getFirst().line());

        // Les deux lignes ont 4 nœuds au total (la ligne 5 inclut le point de route 1) ; départage par numéro croissant
        assertTrue(report.longestLine().isPresent());
        assertEquals(5, report.longestLine().get().line());
        assertEquals(4, report.longestLine().get().nodes());
    }

    @Test
    void sqlStopCountsMatchJavaCityMapOnDefaultCity(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("default.db");
        CityMap city = TestMaps.defaultCity();
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile)) {
            MapStore.save(conn, city, "test-default");
        }

        CityReport report = CityReport.load(dbFile);
        assertEquals(city.busLines().size(), report.stopsByLine().size());
        Map<Integer, Integer> expected = city.busLines().stream()
                .collect(Collectors.toMap(BusLine::number,
                        l -> (int) l.nodeIds().stream().filter(city::isStop).count()));
        for (CityReport.LineStops row : report.stopsByLine()) {
            assertEquals(expected.get(row.line()), row.stops(), "ligne " + row.line());
        }
    }
}
