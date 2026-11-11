package com.pmi.fatture.service.migration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TxtImportStrategyTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void parsesQuotedCsvAndReportsProgress() throws Exception {
        Path file = temporaryDirectory.resolve("clienti.csv");
        Files.writeString(file, "id;name;note\n1;\"Acme; Srl\";\"nota \"\"importante\"\"\"\n"
                + "2;\"Riga uno\nRiga due\";fine\n");
        AtomicLong progress = new AtomicLong();

        List<Map<String, Object>> rows;
        try (TxtImportStrategy strategy = new TxtImportStrategy()) {
            strategy.connect(Map.of("delimiter", ";", "file.CLIENTI", file.toString()));
            rows = strategy.extract(ImportDataset.CLIENTI,
                    Map.of("external_id", "id", "ragione_sociale", "name", "note", "note"),
                    progress::set);
        }

        assertEquals(2, rows.size());
        assertEquals("Acme; Srl", rows.getFirst().get("ragione_sociale"));
        assertEquals("nota \"importante\"", rows.getFirst().get("note"));
        assertEquals("Riga uno\nRiga due", rows.getLast().get("ragione_sociale"));
        assertEquals(2, progress.get());
    }

    @Test
    void mapsNestedJsonFields() throws Exception {
        Path file = temporaryDirectory.resolve("clienti.json");
        Files.writeString(file, """
                [{"id":7,"azienda":{"ragione_sociale":"Esempio SRL"}}]
                """);

        List<Map<String, Object>> rows;
        try (TxtImportStrategy strategy = new TxtImportStrategy()) {
            strategy.connect(Map.of("file.CLIENTI", file.toString()));
            assertEquals(List.of("id", "azienda", "azienda.ragione_sociale"),
                    strategy.availableFields(ImportDataset.CLIENTI));
            rows = strategy.extract(ImportDataset.CLIENTI,
                    Map.of("external_id", "id", "ragione_sociale", "azienda.ragione_sociale"),
                    ignored -> { });
        }

        assertEquals("Esempio SRL", rows.getFirst().get("ragione_sociale"));
    }

    @Test
    void treatsFirstFixedWidthLineAsData() throws Exception {
        Path file = temporaryDirectory.resolve("clienti.txt");
        Files.writeString(file, "01ABCD\n02EFGH\n");

        List<Map<String, Object>> rows;
        try (TxtImportStrategy strategy = new TxtImportStrategy()) {
            strategy.connect(Map.of("delimiter", "fixed", "widths", "2,4",
                    "file.CLIENTI", file.toString()));
            rows = strategy.extract(ImportDataset.CLIENTI,
                    Map.of("external_id", "Campo 1", "ragione_sociale", "Campo 2"),
                    ignored -> { });
        }

        assertEquals(2, rows.size());
        assertEquals("01", rows.getFirst().get("external_id"));
        assertEquals("ABCD", rows.getFirst().get("ragione_sociale"));
    }
}
