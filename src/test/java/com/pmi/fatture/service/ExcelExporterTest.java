package com.pmi.fatture.service;

import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaDocumentoCommerciale;
import com.pmi.fatture.model.RigaFattura;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ExcelExporterTest {
    @TempDir
    Path directory;

    @Test
    void exportsInvoiceToEachSupportedExcelFormatWithNumericRowsAndTotals() throws Exception {
        Fattura invoice = fattura();
        for (String extension : List.of("xlsx", "xls", "xlsm")) {
            Path file = directory.resolve("invoice." + extension);
            ExcelExporter.esporta(invoice, file);

            try (Workbook workbook = WorkbookFactory.create(file.toFile())) {
                var sheet = workbook.getSheetAt(0);
                assertEquals("FATTURA", sheet.getRow(0).getCell(0).getStringCellValue());
                int headerRow = findHeader(sheet);
                Row item = sheet.getRow(headerRow + 1);
                assertEquals("Servizio", item.getCell(0).getStringCellValue());
                assertEquals(2, item.getCell(1).getNumericCellValue());
                assertEquals("", item.getCell(5).getStringCellValue());
                assertEquals(20.0, item.getCell(6).getNumericCellValue());
                assertEquals(4.4, item.getCell(7).getNumericCellValue(), 0.001);
                assertEquals(24.4, item.getCell(8).getNumericCellValue(), 0.001);
                assertEquals(24.4, findTotal(sheet), 0.001);
            }
        }
    }

    @Test
    void exportsCommercialDocumentToEachSupportedExcelFormat() throws Exception {
        DocumentoCommerciale quote = preventivo();
        for (String extension : List.of("xlsx", "xls", "xlsm")) {
            Path file = directory.resolve("quote." + extension);
            ExcelExporter.esporta(quote, file);

            try (Workbook workbook = WorkbookFactory.create(file.toFile())) {
                var sheet = workbook.getSheetAt(0);
                assertEquals("PREVENTIVO DI VENDITA", sheet.getRow(0).getCell(0).getStringCellValue());
                assertEquals("Oggetto", sheet.getRow(5).getCell(0).getStringCellValue());
                assertEquals("Rinnovo assistenza", sheet.getRow(5).getCell(1).getStringCellValue());
                int headerRow = findHeader(sheet);
                Row item = sheet.getRow(headerRow + 1);
                assertEquals("Consulenza", item.getCell(0).getStringCellValue());
                assertEquals(24.4, item.getCell(8).getNumericCellValue(), 0.001);
                assertEquals(24.4, findTotal(sheet), 0.001);
            }
        }
    }

    @Test
    void rejectsUnsupportedExtensionsBeforeCreatingAFile() {
        Path file = directory.resolve("invoice.xlsb");
        assertThrows(IllegalArgumentException.class, () -> ExcelExporter.esporta(fattura(), file));
    }

    private static int findHeader(org.apache.poi.ss.usermodel.Sheet sheet) {
        for (Row row : sheet) {
            if ("Descrizione".equals(row.getCell(0).getStringCellValue())) return row.getRowNum();
        }
        throw new AssertionError("Intestazione delle righe non trovata");
    }

    private static double findTotal(org.apache.poi.ss.usermodel.Sheet sheet) {
        for (Row row : sheet) {
            if (row.getCell(7) != null && row.getCell(7).getCellType() == CellType.STRING
                    && "Totale".equals(row.getCell(7).getStringCellValue())) {
                return row.getCell(8).getNumericCellValue();
            }
        }
        throw new AssertionError("Totale non trovato");
    }

    private static Fattura fattura() {
        Fattura invoice = new Fattura();
        invoice.setNumero(1);
        invoice.setAnno(2026);
        invoice.setData(LocalDate.of(2026, 10, 15));
        invoice.setClienteDenominazione("Cliente Demo");
        invoice.getRighe().add(new RigaFattura(1, 1, "Servizio", new BigDecimal("2"),
                new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("22")));
        return invoice;
    }

    private static DocumentoCommerciale preventivo() {
        DocumentoCommerciale quote = new DocumentoCommerciale();
        quote.setCategoria(DocumentoCommerciale.Categoria.PREVENTIVO);
        quote.setTipo(DocumentoCommerciale.Tipo.VENDITA);
        quote.setNumero(1);
        quote.setAnno(2026);
        quote.setData(LocalDate.of(2026, 10, 15));
        quote.setControparte("Cliente Demo");
        quote.setOggetto("Rinnovo assistenza");
        quote.getRighe().add(new RigaDocumentoCommerciale(1, 1, "Consulenza", new BigDecimal("2"),
                new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("22")));
        return quote;
    }
}
