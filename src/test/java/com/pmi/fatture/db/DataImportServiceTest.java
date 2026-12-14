package com.pmi.fatture.db;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataImportServiceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void parsesSemicolonCsvWithItalianHeadersAndQuotedFields() throws Exception {
        Path file = temporaryDirectory.resolve("clienti.csv");
        Files.writeString(file, """
                Ragione sociale;Partita IVA;Email;Città
                "Rossi; Figli";IT123;info@example.it;Roma
                """);

        List<Map<String, String>> rows = DataImportService.parse(file, DataImportService.Entity.CLIENTI);

        assertEquals(1, rows.size());
        assertEquals("Rossi; Figli", rows.getFirst().get("ragione_sociale"));
        assertEquals("IT123", rows.getFirst().get("piva"));
        assertEquals("Roma", rows.getFirst().get("citta"));
    }

    @Test
    void parsesJsonArraysAndEnglishFieldAliases() throws Exception {
        Path file = temporaryDirectory.resolve("products.json");
        Files.writeString(file, """
                {"prodotti":[{"code":"SVC-1","description":"Consulenza","price":"1.234,50","unit":"ora"}]}
                """);

        List<Map<String, String>> rows = DataImportService.parse(file, DataImportService.Entity.PRODOTTI);

        assertEquals("SVC-1", rows.getFirst().get("codice"));
        assertEquals("Consulenza", rows.getFirst().get("descrizione"));
        assertEquals("1.234,50", rows.getFirst().get("prezzo"));
        assertEquals("ora", rows.getFirst().get("unita_misura"));
    }

    @Test
    void parsesExcelWorkbookAndFormulaValues() throws Exception {
        Path file = temporaryDirectory.resolve("products.xlsx");
        try (Workbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet("Prodotti");
            var header = sheet.createRow(0);
            header.createCell(0).setCellValue("Codice");
            header.createCell(1).setCellValue("Descrizione");
            header.createCell(2).setCellValue("Prezzo");
            var product = sheet.createRow(1);
            product.createCell(0).setCellValue("P-1");
            product.createCell(1).setCellValue("Licenza");
            product.createCell(2).setCellValue(19.9);
            try (var output = Files.newOutputStream(file)) {
                workbook.write(output);
            }
        }

        List<Map<String, String>> rows = DataImportService.parse(file, DataImportService.Entity.PRODOTTI);

        assertEquals("P-1", rows.getFirst().get("codice"));
        assertEquals("Licenza", rows.getFirst().get("descrizione"));
        assertEquals("19.9", rows.getFirst().get("prezzo"));
    }

    @Test
    void rejectsRowsWithoutRequiredBusinessIdentity() throws Exception {
        Path file = temporaryDirectory.resolve("clienti.tsv");
        Files.writeString(file, "email\tnome\ninfo@example.it\t\n");

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> DataImportService.parse(file, DataImportService.Entity.CLIENTI));

        assertTrue(exception.getMessage().contains("ragione_sociale"));
    }

    @Test
    void rejectsMalformedQuotedDelimitedFiles() throws Exception {
        Path file = temporaryDirectory.resolve("clienti.csv");
        Files.writeString(file, "ragione_sociale\n\"Cliente senza chiusura");

        assertThrows(IllegalArgumentException.class,
                () -> DataImportService.parse(file, DataImportService.Entity.CLIENTI));
    }
}
