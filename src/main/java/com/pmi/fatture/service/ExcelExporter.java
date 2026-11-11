package com.pmi.fatture.service;

import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaDocumentoCommerciale;
import com.pmi.fatture.model.RigaFattura;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbookType;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;

public final class ExcelExporter {
    private static final int COLUMN_COUNT = 9;

    private ExcelExporter() {
    }

    public static void esporta(Fattura fattura, Path destinazione) {
        Objects.requireNonNull(fattura, "La fattura è obbligatoria.");
        scrivi(destinazione, workbook -> scriviFattura(workbook, fattura));
    }

    public static void esporta(DocumentoCommerciale documento, Path destinazione) {
        Objects.requireNonNull(documento, "Il documento è obbligatorio.");
        scrivi(destinazione, workbook -> scriviDocumento(workbook, documento));
    }

    private static void scrivi(Path destinazione, WorkbookWriter writer) {
        Objects.requireNonNull(destinazione, "Il percorso di esportazione è obbligatorio.");
        Workbook workbook = nuovoWorkbook(destinazione);
        try (workbook; OutputStream output = Files.newOutputStream(destinazione)) {
            writer.write(workbook);
            workbook.write(output);
        } catch (IOException e) {
            throw new UncheckedIOException("Errore durante l'esportazione Excel: " + e.getMessage(), e);
        }
    }

    private static Workbook nuovoWorkbook(Path destinazione) {
        String filename = destinazione.getFileName().toString().toLowerCase(Locale.ROOT);
        if (filename.endsWith(".xls")) return new HSSFWorkbook();
        if (filename.endsWith(".xlsx")) {
            SXSSFWorkbook workbook = new SXSSFWorkbook(100);
            workbook.setCompressTempFiles(true);
            return workbook;
        }
        if (filename.endsWith(".xlsm")) return new XSSFWorkbook(XSSFWorkbookType.XLSM);
        throw new IllegalArgumentException(
                "Formato Excel non supportato. Usare .xlsx, .xls o .xlsm; .xlsb non è disponibile.");
    }

    private static void scriviFattura(Workbook workbook, Fattura fattura) {
        Sheet sheet = workbook.createSheet("Fattura");
        Styles styles = new Styles(workbook);
        int rowIndex = titolo(sheet, styles, "FATTURA");
        rowIndex = metadato(sheet, rowIndex, "Numero fattura", fattura.numeroFormattato());
        rowIndex = metadato(sheet, rowIndex, "Data", data(fattura.getData()));
        rowIndex = metadato(sheet, rowIndex, "Oggetto", fattura.getOggetto());
        rowIndex = metadato(sheet, rowIndex, "Scadenza", data(fattura.getDataScadenza()));
        rowIndex = metadato(sheet, rowIndex, "Stato", fattura.getStato());
        rowIndex = metadato(sheet, rowIndex, "Cliente", fattura.getClienteDenominazione());
        rowIndex = metadato(sheet, rowIndex, "Partita IVA", fattura.getClientePiva());
        rowIndex = metadato(sheet, rowIndex, "Codice fiscale", fattura.getClienteCf());
        rowIndex = metadato(sheet, rowIndex, "Indirizzo", fattura.getClienteIndirizzo());
        rowIndex = metadato(sheet, rowIndex, "CAP e città",
                (valore(fattura.getClienteCap()) + " " + valore(fattura.getClienteCitta())).trim());
        rowIndex = metadato(sheet, rowIndex, "Provincia", fattura.getClienteProvincia());
        rowIndex = metadato(sheet, rowIndex, "Email", fattura.getClienteEmail());
        rowIndex = metadato(sheet, rowIndex, "Telefono", fattura.getClienteTelefono());
        rowIndex = metadato(sheet, rowIndex, "Pagamento", fattura.getPagamento());
        rowIndex = metadato(sheet, rowIndex, "Note", fattura.getNote());

        int header = intestazioneRighe(sheet, rowIndex + 1, styles);
        int next = scriviRigheFattura(sheet, header + 1, fattura, styles);
        scriviTotali(sheet, next + 1, fattura.imponibile(), fattura.iva(), fattura.totale(), styles);
        configura(sheet, header, next);
    }

    private static void scriviDocumento(Workbook workbook, DocumentoCommerciale documento) {
        String sheetName = documento.getCategoria() == DocumentoCommerciale.Categoria.PREVENTIVO
                ? "Preventivo" : "Ordine";
        Sheet sheet = workbook.createSheet(sheetName);
        Styles styles = new Styles(workbook);
        String title = documento.getCategoria().name()
                + (documento.getTipo() == DocumentoCommerciale.Tipo.VENDITA
                ? " DI VENDITA" : " DI ACQUISTO");
        int rowIndex = titolo(sheet, styles, title);
        rowIndex = metadato(sheet, rowIndex, "Numero documento", documento.numeroFormattato());
        rowIndex = metadato(sheet, rowIndex, "Data", data(documento.getData()));
        rowIndex = metadato(sheet, rowIndex, "Consegna", data(documento.getConsegna()));
        rowIndex = metadato(sheet, rowIndex, "Valido fino al", data(documento.getValidoFinoAl()));
        rowIndex = metadato(sheet, rowIndex, "Oggetto", documento.getOggetto());
        rowIndex = metadato(sheet, rowIndex, "Stato", documento.getStato());
        rowIndex = metadato(sheet, rowIndex,
                documento.getTipo() == DocumentoCommerciale.Tipo.VENDITA ? "Cliente" : "Fornitore",
                documento.getControparte());
        rowIndex = metadato(sheet, rowIndex, "Riferimento", documento.getRiferimento());
        rowIndex = metadato(sheet, rowIndex, "Note", documento.getNote());

        int header = intestazioneRighe(sheet, rowIndex + 1, styles);
        int next = scriviRigheDocumento(sheet, header + 1, documento, styles);
        scriviTotali(sheet, next + 1, documento.imponibile(), documento.iva(), documento.totale(), styles);
        configura(sheet, header, next);
    }

    private static int titolo(Sheet sheet, Styles styles, String title) {
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);
        cell.setCellValue(title);
        cell.setCellStyle(styles.title);
        return 1;
    }

    private static int metadato(Sheet sheet, int rowIndex, String label, String value) {
        Row row = sheet.createRow(rowIndex++);
        row.createCell(0).setCellValue(label);
        row.createCell(1).setCellValue(value == null ? "" : value);
        return rowIndex;
    }

    private static int intestazioneRighe(Sheet sheet, int rowIndex, Styles styles) {
        Row header = sheet.createRow(rowIndex);
        String[] columns = {
                "Descrizione", "Quantità", "Prezzo unitario (€)", "Sconto (%)", "IVA (%)",
                "Natura IVA", "Imponibile (€)", "IVA (€)", "Totale (€)"
        };
        for (int i = 0; i < columns.length; i++) {
            Cell cell = header.createCell(i);
            cell.setCellValue(columns[i]);
            cell.setCellStyle(styles.header);
        }
        return rowIndex;
    }

    private static int scriviRigheFattura(Sheet sheet, int rowIndex, Fattura fattura, Styles styles) {
        for (RigaFattura riga : fattura.getRighe()) {
            scriviRiga(sheet.createRow(rowIndex++), riga.descrizione(), riga.quantita(),
                    riga.prezzoUnitario(), riga.scontoPercentuale(), riga.aliquotaIva(),
                    riga.naturaIva(), riga.imponibileRiga(), riga.ivaRiga(), styles);
        }
        return rowIndex;
    }

    private static int scriviRigheDocumento(
            Sheet sheet, int rowIndex, DocumentoCommerciale documento, Styles styles) {
        for (RigaDocumentoCommerciale riga : documento.getRighe()) {
            scriviRiga(sheet.createRow(rowIndex++), riga.descrizione(), riga.quantita(),
                    riga.prezzoUnitario(), riga.scontoPercentuale(), riga.aliquotaIva(),
                    riga.naturaIva(), riga.imponibileRiga(), riga.ivaRiga(), styles);
        }
        return rowIndex;
    }

    private static void scriviRiga(Row row, String descrizione, java.math.BigDecimal quantita,
                                   java.math.BigDecimal prezzo, java.math.BigDecimal sconto,
                                   java.math.BigDecimal aliquotaIva, String naturaIva,
                                   java.math.BigDecimal imponibile,
                                   java.math.BigDecimal iva, Styles styles) {
        testo(row, 0, descrizione);
        numero(row, 1, quantita, styles.decimal);
        numero(row, 2, prezzo, styles.decimal);
        numero(row, 3, sconto, styles.decimal);
        numero(row, 4, aliquotaIva, styles.decimal);
        testo(row, 5, com.pmi.fatture.model.NaturaIva.daCodice(naturaIva).codice());
        numero(row, 6, imponibile, styles.money);
        numero(row, 7, iva, styles.money);
        numero(row, 8, imponibile.add(iva), styles.money);
    }

    private static void scriviTotali(Sheet sheet, int rowIndex, java.math.BigDecimal imponibile,
                                     java.math.BigDecimal iva, java.math.BigDecimal totale, Styles styles) {
        totale(sheet.createRow(rowIndex++), "Imponibile", imponibile, styles);
        totale(sheet.createRow(rowIndex++), "IVA", iva, styles);
        totale(sheet.createRow(rowIndex), "Totale", totale, styles);
    }

    private static void totale(Row row, String label, java.math.BigDecimal value, Styles styles) {
        Cell labelCell = row.createCell(7);
        labelCell.setCellValue(label);
        labelCell.setCellStyle(styles.total);
        Cell valueCell = row.createCell(8);
        valueCell.setCellValue(value.doubleValue());
        valueCell.setCellStyle(styles.totalMoney);
    }

    private static void configura(Sheet sheet, int header, int next) {
        sheet.createFreezePane(0, header + 1);
        sheet.setAutoFilter(new CellRangeAddress(header, Math.max(header, next - 1), 0, COLUMN_COUNT - 1));
        if (sheet instanceof SXSSFSheet streamingSheet) {
            streamingSheet.setColumnWidth(0, 60 * 256);
            streamingSheet.setColumnWidth(1, 12 * 256);
            for (int column = 2; column < COLUMN_COUNT; column++) {
                streamingSheet.setColumnWidth(column, 15 * 256);
            }
        } else {
            for (int column = 0; column < COLUMN_COUNT; column++) {
                sheet.autoSizeColumn(column);
            }
            sheet.setColumnWidth(0, Math.min(sheet.getColumnWidth(0), 60 * 256));
            sheet.setColumnWidth(1, Math.max(sheet.getColumnWidth(1), 12 * 256));
            for (int column = 2; column < COLUMN_COUNT; column++) {
                sheet.setColumnWidth(column, Math.max(sheet.getColumnWidth(column), 15 * 256));
            }
        }
    }

    private static void testo(Row row, int column, String value) {
        row.createCell(column).setCellValue(value == null ? "" : value);
    }

    private static void numero(Row row, int column, java.math.BigDecimal value, CellStyle style) {
        Cell cell = row.createCell(column);
        cell.setCellValue(value.doubleValue());
        cell.setCellStyle(style);
    }

    private static String data(java.time.LocalDate value) {
        return value == null ? "" : value.toString();
    }

    private static String valore(String value) {
        return value == null ? "" : value;
    }

    private interface WorkbookWriter {
        void write(Workbook workbook);
    }

    private static final class Styles {
        private final CellStyle title;
        private final CellStyle header;
        private final CellStyle decimal;
        private final CellStyle money;
        private final CellStyle total;
        private final CellStyle totalMoney;

        private Styles(Workbook workbook) {
            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 16);
            title = workbook.createCellStyle();
            title.setFont(titleFont);

            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            header = workbook.createCellStyle();
            header.setFont(headerFont);
            header.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            DataFormat format = workbook.createDataFormat();
            decimal = workbook.createCellStyle();
            decimal.setDataFormat(format.getFormat("#,##0.##"));
            money = workbook.createCellStyle();
            money.setDataFormat(format.getFormat("#,##0.00"));

            Font totalFont = workbook.createFont();
            totalFont.setBold(true);
            total = workbook.createCellStyle();
            total.setFont(totalFont);
            totalMoney = workbook.createCellStyle();
            totalMoney.cloneStyleFrom(total);
            totalMoney.setDataFormat(format.getFormat("#,##0.00"));
        }
    }
}
