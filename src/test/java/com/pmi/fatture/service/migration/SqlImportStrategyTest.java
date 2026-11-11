package com.pmi.fatture.service.migration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlImportStrategyTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void readsSqliteSourceWithoutChangingIt() throws Exception {
        Path file = temporaryDirectory.resolve("source.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE clienti (id INTEGER, ragione_sociale TEXT)");
            statement.execute("INSERT INTO clienti VALUES (42, 'Esempio SRL')");
        }

        List<Map<String, Object>> rows;
        try (SqlImportStrategy strategy = new SqlImportStrategy()) {
            strategy.connect(Map.of("engine", "sqlite", "database", file.toString(),
                    "table.CLIENTI", "clienti"));
            rows = strategy.extract(ImportDataset.CLIENTI,
                    Map.of("external_id", "id", "ragione_sociale", "ragione_sociale"),
                    ignored -> { });
        }

        assertEquals(1, rows.size());
        assertEquals(42, ((Number) rows.getFirst().get("external_id")).intValue());
        assertEquals("Esempio SRL", rows.getFirst().get("ragione_sociale"));
    }

    @Test
    void detectsLegacyTableNamesAndColumnAliasesForSelectedSqlSchema() throws Exception {
        assertEquals("righe_fatture", SqlSchemaAutoDetector.findTable(
                ImportDataset.RIGHE_VENDITA, List.of("clienti", "righe_fatture")).orElseThrow());
        assertEquals("codice_natura_iva", SqlSchemaAutoDetector.findField(
                ImportDataset.RIGHE_VENDITA, "natura_iva",
                List.of("fattura_id", "descrizione", "codice_natura_iva")));
        assertEquals("fattura_fornitore_id", SqlSchemaAutoDetector.findField(
                ImportDataset.RIGHE_ACQUISTO, "fattura_external_id",
                List.of("id", "fattura_fornitore_id", "descrizione")));
        assertEquals("sconto", SqlSchemaAutoDetector.findField(
                ImportDataset.RIGHE_VENDITA, "sconto_percentuale",
                List.of("prezzo_unitario", "sconto", "aliquota_iva")));
        assertTrue(SqlSchemaAutoDetector.findTable(
                ImportDataset.FATTURE_VENDITA, List.of("clienti", "prodotti")).isEmpty());
    }

    @Test
    void discoversAvailableTablesInSelectedSqliteDatabase() throws Exception {
        Path file = temporaryDirectory.resolve("tables.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE clienti (id INTEGER, ragione_sociale TEXT)");
            statement.execute("CREATE TABLE righe_fatture (id INTEGER, fattura_id INTEGER)");
        }

        try (SqlImportStrategy strategy = new SqlImportStrategy()) {
            strategy.connect(Map.of("engine", "sqlite", "database", file.toString()));
            assertEquals(List.of("clienti", "righe_fatture"), strategy.availableTables());
            assertTrue(strategy.availableFields(ImportDataset.RIGHE_VENDITA, "righe_fatture")
                    .contains("fattura_id"));
        }
    }
}
