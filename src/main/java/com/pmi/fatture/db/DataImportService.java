package com.pmi.fatture.db;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class DataImportService {
    private static final long MAX_IMPORT_BYTES = 64L * 1024 * 1024;
    private static final ObjectMapper JSON = new ObjectMapper();

    private DataImportService() {
    }

    public enum Entity {
        CLIENTI("Clienti", "clienti", List.of("ragione_sociale", "piva", "cf", "indirizzo", "cap",
                "citta", "provincia", "email", "telefono", "pec", "codice_destinatario", "nazione")),
        FORNITORI("Fornitori", "fornitori", List.of("ragione_sociale", "piva", "cf", "indirizzo", "cap",
                "citta", "provincia", "email", "telefono")),
        PRODOTTI("Prodotti e servizi", "prodotti",
                List.of("codice", "descrizione", "prezzo", "unita_misura", "attivo"));

        private final String label;
        private final String jsonKey;
        private final List<String> fields;

        Entity(String label, String jsonKey, List<String> fields) {
            this.label = label;
            this.jsonKey = jsonKey;
            this.fields = fields;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public record ImportResult(int imported, int skipped) {
    }

    public static ImportResult importFile(Path source, Entity entity) throws IOException, SQLException {
        List<Map<String, String>> rows = parse(source, entity);
        try (Connection connection = Database.conn()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                int imported = entity == Entity.PRODOTTI
                        ? importProducts(connection, rows)
                        : importPartners(connection, entity, rows);
                connection.commit();
                return new ImportResult(imported, rows.size() - imported);
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    static List<Map<String, String>> parse(Path source, Entity entity) throws IOException {
        if (!Files.isRegularFile(source)) {
            throw new IOException("Il file selezionato non esiste.");
        }
        if (Files.size(source) > MAX_IMPORT_BYTES) {
            throw new IOException("Il file supera il limite di 64 MiB.");
        }
        String extension = extension(source);
        List<Map<String, String>> rows = switch (extension) {
            case "csv", "tsv", "txt" -> parseDelimited(source, entity, extension);
            case "json" -> parseJson(source, entity);
            case "xlsx", "xls", "xlsm" -> parseWorkbook(source, entity);
            default -> throw new IllegalArgumentException("Formato non supportato: ." + extension);
        };
        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Il file non contiene righe da importare.");
        }
        return rows;
    }

    private static List<Map<String, String>> parseDelimited(Path source, Entity entity, String extension)
            throws IOException {
        String content = Files.readString(source, StandardCharsets.UTF_8);
        if (content.startsWith("\uFEFF")) content = content.substring(1);
        List<List<String>> records = parseDelimitedRecords(content, delimiter(content, extension));
        if (records.isEmpty()) throw new IllegalArgumentException("Il file non contiene intestazioni.");
        return mapRows(records.getFirst(), records.subList(1, records.size()), entity);
    }

    private static List<List<String>> parseDelimitedRecords(String content, char delimiter) {
        List<List<String>> records = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < content.length(); i++) {
            char current = content.charAt(i);
            if (quoted) {
                if (current == '"') {
                    if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(current);
                }
            } else if (current == '"' && field.isEmpty()) {
                quoted = true;
            } else if (current == delimiter) {
                row.add(field.toString());
                field.setLength(0);
            } else if (current == '\n' || current == '\r') {
                if (current == '\r' && i + 1 < content.length() && content.charAt(i + 1) == '\n') i++;
                row.add(field.toString());
                field.setLength(0);
                if (row.stream().anyMatch(value -> !value.isBlank())) records.add(row);
                row = new ArrayList<>();
            } else {
                field.append(current);
            }
        }
        if (quoted) throw new IllegalArgumentException("Il file contiene un campo tra virgolette non chiuso.");
        row.add(field.toString());
        if (row.stream().anyMatch(value -> !value.isBlank())) records.add(row);
        return records;
    }

    private static char delimiter(String content, String extension) {
        if (extension.equals("tsv")) return '\t';
        if (extension.equals("csv")) {
            String firstLine = content.lines().findFirst().orElse("");
            return count(firstLine, ';') > count(firstLine, ',') ? ';' : ',';
        }
        String firstLine = content.lines().findFirst().orElse("");
        if (count(firstLine, '\t') > 0) return '\t';
        return count(firstLine, ';') > count(firstLine, ',') ? ';' : ',';
    }

    private static int count(String value, char character) {
        int result = 0;
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) == character) result++;
        }
        return result;
    }

    private static List<Map<String, String>> parseJson(Path source, Entity entity) throws IOException {
        JsonNode root = JSON.readTree(source.toFile());
        if (root == null) throw new IllegalArgumentException("Il file JSON è vuoto.");
        JsonNode records = root;
        if (root.isObject()) {
            JsonNode namedRecords = root.get(entity.jsonKey);
            if (namedRecords != null) records = namedRecords;
            else if (root.size() == 1 && root.elements().next().isArray()) {
                records = root.elements().next();
            }
        }
        List<JsonNode> objects = new ArrayList<>();
        if (records.isArray()) {
            records.forEach(objects::add);
        } else if (records.isObject()) {
            objects.add(records);
        } else {
            throw new IllegalArgumentException("Il JSON deve contenere un oggetto o un array di oggetti.");
        }
        if (objects.isEmpty()) throw new IllegalArgumentException("Il JSON non contiene righe da importare.");

        List<Map<String, String>> rows = new ArrayList<>();
        for (int index = 0; index < objects.size(); index++) {
            JsonNode object = objects.get(index);
            if (!object.isObject()) {
                throw new IllegalArgumentException("La riga JSON " + (index + 1) + " non è un oggetto.");
            }
            Map<String, String> row = new LinkedHashMap<>();
            object.fields().forEachRemaining(entry ->
                    row.put(normalize(entry.getKey()), jsonValue(entry.getValue())));
            rows.add(row);
        }
        return validateRows(rows, entity);
    }

    private static String jsonValue(JsonNode value) {
        if (value == null || value.isNull()) return "";
        if (value.isValueNode()) return value.asText();
        return value.toString();
    }

    private static List<Map<String, String>> parseWorkbook(Path source, Entity entity) throws IOException {
        try (Workbook workbook = WorkbookFactory.create(source.toFile())) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new IllegalArgumentException("Il foglio Excel non contiene fogli.");
            }
            var sheet = workbook.getSheetAt(0);
            Row header = sheet.getRow(sheet.getFirstRowNum());
            if (header == null) throw new IllegalArgumentException("Il foglio Excel non contiene intestazioni.");
            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
            List<String> headers = new ArrayList<>();
            for (int cell = 0; cell < header.getLastCellNum(); cell++) {
                headers.add(formatter.formatCellValue(header.getCell(cell), evaluator));
            }
            List<List<String>> records = new ArrayList<>();
            for (int rowIndex = header.getRowNum() + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null) continue;
                List<String> values = new ArrayList<>();
                for (int cell = 0; cell < headers.size(); cell++) {
                    values.add(formatter.formatCellValue(row.getCell(cell), evaluator));
                }
                records.add(values);
            }
            return mapRows(headers, records, entity);
        }
    }

    private static List<Map<String, String>> mapRows(List<String> headers, List<List<String>> values,
                                                      Entity entity) {
        List<Map<String, String>> rows = new ArrayList<>();
        for (List<String> record : values) {
            Map<String, String> row = new LinkedHashMap<>();
            for (int column = 0; column < headers.size(); column++) {
                if (column < record.size()) {
                    row.put(normalize(headers.get(column)), record.get(column).trim());
                }
            }
            if (row.values().stream().anyMatch(value -> !value.isBlank())) rows.add(row);
        }
        return validateRows(rows, entity);
    }

    private static List<Map<String, String>> validateRows(List<Map<String, String>> rows, Entity entity) {
        Set<String> recognized = new HashSet<>(entity.fields);
        Map<String, String> aliases = aliases(entity);
        boolean requiredHeaderFound = false;
        List<Map<String, String>> normalizedRows = new ArrayList<>();
        for (Map<String, String> input : rows) {
            Map<String, String> row = new LinkedHashMap<>();
            for (Map.Entry<String, String> field : input.entrySet()) {
                String canonical = aliases.getOrDefault(field.getKey(), field.getKey());
                if (recognized.contains(canonical)) {
                    row.put(canonical, field.getValue().trim());
                    if (entity == Entity.PRODOTTI ? canonical.equals("descrizione")
                            : canonical.equals("ragione_sociale")) requiredHeaderFound = true;
                }
            }
            normalizedRows.add(row);
        }
        if (!requiredHeaderFound) {
            String required = entity == Entity.PRODOTTI ? "descrizione" : "ragione_sociale";
            throw new IllegalArgumentException("Manca l'intestazione obbligatoria '" + required + "'.");
        }
        for (int index = 0; index < normalizedRows.size(); index++) {
            Map<String, String> row = normalizedRows.get(index);
            String required = entity == Entity.PRODOTTI ? "descrizione" : "ragione_sociale";
            if (value(row, required).isBlank()) {
                throw new IllegalArgumentException("Valore obbligatorio '" + required
                        + "' mancante alla riga " + (index + 2) + ".");
            }
            if (entity == Entity.PRODOTTI && !value(row, "prezzo").isBlank()) {
                parsePrice(value(row, "prezzo"), index + 2);
            }
            if (entity == Entity.PRODOTTI) parseBoolean(value(row, "attivo"), index + 2);
        }
        return normalizedRows;
    }

    private static Map<String, String> aliases(Entity entity) {
        Map<String, String> aliases = new LinkedHashMap<>();
        if (entity == Entity.CLIENTI || entity == Entity.FORNITORI) {
            addAliases(aliases, "ragione_sociale", "ragione sociale", "denominazione", "nome", "name", "company");
            addAliases(aliases, "piva", "partita iva", "vat", "vat number");
            addAliases(aliases, "cf", "codice fiscale", "fiscal code");
            addAliases(aliases, "indirizzo", "address");
            addAliases(aliases, "cap", "zip", "postal code", "postcode");
            addAliases(aliases, "citta", "città", "city");
            addAliases(aliases, "provincia", "province");
            addAliases(aliases, "email", "e-mail");
            addAliases(aliases, "telefono", "phone", "telephone");
            if (entity == Entity.CLIENTI) {
                addAliases(aliases, "pec", "posta elettronica certificata");
                addAliases(aliases, "codice_destinatario", "codice destinatario", "codice sdi", "sdi", "destinatario");
                addAliases(aliases, "nazione", "country", "paese");
            }
        } else {
            addAliases(aliases, "codice", "code", "sku");
            addAliases(aliases, "descrizione", "description", "prodotto", "servizio", "name", "nome");
            addAliases(aliases, "prezzo", "price", "unit price");
            addAliases(aliases, "unita_misura", "unità di misura", "unita di misura", "unit", "uom");
            addAliases(aliases, "attivo", "active", "enabled");
        }
        return aliases;
    }

    private static void addAliases(Map<String, String> aliases, String canonical, String... names) {
        aliases.put(normalize(canonical), canonical);
        for (String name : names) aliases.put(normalize(name), canonical);
    }

    private static String normalize(String value) {
        String ascii = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        return ascii.replaceAll("[^a-z0-9]", "");
    }

    private static String extension(Path source) {
        String name = source.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static int importPartners(Connection connection, Entity entity, List<Map<String, String>> rows)
            throws SQLException {
        String table = entity == Entity.CLIENTI ? "clienti" : "fornitori";
        boolean clienti = entity == Entity.CLIENTI;
        String insertSql = clienti
                ? "INSERT INTO clienti (ragione_sociale,piva,cf,indirizzo,cap,citta,provincia,email,telefono,"
                + "pec,codice_destinatario,nazione) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)"
                : "INSERT INTO fornitori (ragione_sociale,piva,cf,indirizzo,cap,citta,provincia,email,telefono) "
                + "VALUES (?,?,?,?,?,?,?,?,?)";
        String existsSql = "SELECT 1 FROM " + table
                + " WHERE (? <> '' AND piva = ?) OR (? <> '' AND cf = ?)"
                + " OR (? = '' AND ? = '' AND ragione_sociale = ?) LIMIT 1";
        int imported = 0;
        Set<String> seen = new HashSet<>();
        try (PreparedStatement exists = connection.prepareStatement(existsSql);
             PreparedStatement insert = connection.prepareStatement(insertSql)) {
            for (Map<String, String> row : rows) {
                String name = value(row, "ragione_sociale");
                String vat = value(row, "piva");
                String fiscalCode = value(row, "cf");
                String identity = identity(vat, fiscalCode, name);
                if (!seen.add(identity) || exists(exists, vat, fiscalCode, name)) continue;
                insert.setString(1, name);
                insert.setString(2, vat);
                insert.setString(3, fiscalCode);
                insert.setString(4, value(row, "indirizzo"));
                insert.setString(5, value(row, "cap"));
                insert.setString(6, value(row, "citta"));
                insert.setString(7, value(row, "provincia"));
                insert.setString(8, value(row, "email"));
                insert.setString(9, value(row, "telefono"));
                if (clienti) {
                    insert.setString(10, value(row, "pec"));
                    insert.setString(11, value(row, "codice_destinatario").toUpperCase());
                    String nazione = value(row, "nazione");
                    insert.setString(12, nazione.isBlank() ? "IT" : nazione.toUpperCase());
                }
                insert.executeUpdate();
                imported++;
            }
        }
        return imported;
    }

    private static boolean exists(PreparedStatement statement, String vat, String fiscalCode, String name)
            throws SQLException {
        statement.setString(1, vat);
        statement.setString(2, vat);
        statement.setString(3, fiscalCode);
        statement.setString(4, fiscalCode);
        statement.setString(5, vat);
        statement.setString(6, fiscalCode);
        statement.setString(7, name);
        try (ResultSet result = statement.executeQuery()) {
            return result.next();
        }
    }

    private static int importProducts(Connection connection, List<Map<String, String>> rows) throws SQLException {
        String insertSql = "INSERT INTO prodotti (codice,descrizione,prezzo,unita_misura,attivo) VALUES (?,?,?,?,?)";
        String existsSql = "SELECT 1 FROM prodotti WHERE (? <> '' AND codice = ?) "
                + "OR (? = '' AND descrizione = ?) LIMIT 1";
        int imported = 0;
        Set<String> seen = new HashSet<>();
        try (PreparedStatement exists = connection.prepareStatement(existsSql);
             PreparedStatement insert = connection.prepareStatement(insertSql)) {
            for (int index = 0; index < rows.size(); index++) {
                Map<String, String> row = rows.get(index);
                String code = value(row, "codice");
                String description = value(row, "descrizione");
                String identity = code.isBlank() ? "description:" + description.toLowerCase(Locale.ROOT)
                        : "code:" + code.toLowerCase(Locale.ROOT);
                exists.setString(1, code);
                exists.setString(2, code);
                exists.setString(3, code);
                exists.setString(4, description);
                boolean alreadyExists;
                try (ResultSet result = exists.executeQuery()) {
                    alreadyExists = result.next();
                }
                if (!seen.add(identity) || alreadyExists) continue;
                insert.setString(1, code);
                insert.setString(2, description);
                insert.setBigDecimal(3, value(row, "prezzo").isBlank()
                        ? BigDecimal.ZERO : parsePrice(value(row, "prezzo"), index + 2));
                insert.setString(4, value(row, "unita_misura").isBlank() ? "pz" : value(row, "unita_misura"));
                insert.setBoolean(5, parseBoolean(value(row, "attivo"), index + 2));
                insert.executeUpdate();
                imported++;
            }
        }
        return imported;
    }

    private static String identity(String vat, String fiscalCode, String name) {
        if (!vat.isBlank()) return "piva:" + vat.toLowerCase(Locale.ROOT);
        if (!fiscalCode.isBlank()) return "cf:" + fiscalCode.toLowerCase(Locale.ROOT);
        return "name:" + name.toLowerCase(Locale.ROOT);
    }

    private static String value(Map<String, String> row, String field) {
        return row.getOrDefault(field, "").trim();
    }

    private static BigDecimal parsePrice(String value, int rowNumber) {
        String normalized = value.replaceAll("[^0-9,.-]", "");
        int comma = normalized.lastIndexOf(',');
        int dot = normalized.lastIndexOf('.');
        if (comma >= 0 && dot >= 0) {
            normalized = comma > dot ? normalized.replace(".", "").replace(',', '.')
                    : normalized.replace(",", "");
        } else if (comma >= 0) {
            normalized = normalized.replace(',', '.');
        }
        try {
            return new BigDecimal(normalized);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Prezzo non valido alla riga " + rowNumber + ": " + value,
                    exception);
        }
    }

    private static boolean parseBoolean(String value, int rowNumber) {
        if (value.isBlank()) return true;
        return switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "si", "sì", "yes", "true", "1", "attivo", "active" -> true;
            case "no", "false", "0", "inattivo", "inactive" -> false;
            default -> throw new IllegalArgumentException("Valore 'attivo' non riconosciuto alla riga "
                    + rowNumber + ": " + value);
        };
    }
}
