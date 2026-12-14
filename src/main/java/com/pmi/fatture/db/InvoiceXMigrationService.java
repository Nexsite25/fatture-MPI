package com.pmi.fatture.db;

import com.pmi.fatture.service.AliquoteIva;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class InvoiceXMigrationService {
    private static final Pattern INSERT = Pattern.compile(
            "(?is)^\\s*INSERT\\s+(?:IGNORE\\s+)?INTO\\s+"
                    + "(?:`[^`]+`\\s*\\.\\s*)?`?([\\w]+)`?\\s*\\((.*?)\\)\\s*VALUES\\s*(.*)$");
    private static final Map<String, String> COMPANY_SETTINGS = Map.of(
            "ragione_sociale", "azienda.ragione_sociale",
            "piva", "azienda.piva",
            "indirizzo", "azienda.indirizzo",
            "cap", "azienda.cap",
            "localita", "azienda.citta",
            "provincia", "azienda.provincia",
            "email", "azienda.email",
            "telefono", "azienda.telefono");

    private InvoiceXMigrationService() {
    }

    public static MigrationResult importCompanySettings(Path source) throws IOException, SQLException {
        Map<String, String> available = readCompanySettings(source);
        if (available.isEmpty()) {
            throw new IllegalArgumentException("Il dump non contiene dati aziendali InvoiceX importabili.");
        }

        Map<String, String> imported = new LinkedHashMap<>();
        List<String> alreadyConfigured = new ArrayList<>();
        try (Connection connection = Database.conn()) {
            connection.setAutoCommit(false);
            try {
                for (Map.Entry<String, String> entry : available.entrySet()) {
                    String key = entry.getKey();
                    try (PreparedStatement select =
                                 connection.prepareStatement("SELECT valore FROM impostazioni WHERE chiave=?")) {
                        select.setString(1, key);
                        try (ResultSet result = select.executeQuery()) {
                            if (result.next() && result.getString(1) != null
                                    && !result.getString(1).isBlank()) {
                                alreadyConfigured.add(key);
                                continue;
                            }
                        }
                    }
                    try (PreparedStatement upsert = connection.prepareStatement(
                            "INSERT INTO impostazioni (chiave,valore) VALUES (?,?) "
                                    + "ON DUPLICATE KEY UPDATE valore=VALUES(valore)")) {
                        upsert.setString(1, key);
                        upsert.setString(2, entry.getValue());
                        upsert.executeUpdate();
                        imported.put(key, entry.getValue());
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
        return new MigrationResult(List.copyOf(imported.keySet()), List.copyOf(alreadyConfigured));
    }

    static Map<String, String> readCompanySettings(Path source) throws IOException {
        Map<String, String> profile = new LinkedHashMap<>();
        Set<String> bankAccounts = new LinkedHashSet<>();
        Set<BigDecimal> vatRates = new LinkedHashSet<>();
        boolean[] profileFound = {false};

        try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
            DatabaseBackupService.readStatements(reader, sql -> {
                Matcher matcher = INSERT.matcher(sql);
                if (!matcher.matches()) return;
                String table = matcher.group(1).toLowerCase(Locale.ROOT);
                List<String> columns = splitCommaSeparated(matcher.group(2)).stream()
                        .map(InvoiceXMigrationService::unquoteIdentifier)
                        .map(name -> name.toLowerCase(Locale.ROOT))
                        .toList();
                for (List<String> row : parseRows(matcher.group(3))) {
                    if (row.size() != columns.size()) {
                        throw new IllegalArgumentException(
                                "Una riga InvoiceX non corrisponde al numero di colonne dichiarato.");
                    }
                    Map<String, String> values = new LinkedHashMap<>();
                    for (int index = 0; index < columns.size(); index++) {
                        values.put(columns.get(index), decodeSqlValue(row.get(index)));
                    }
                    if ("dati_azienda".equals(table)) {
                        if (profileFound[0]) {
                            throw new IllegalArgumentException(
                                    "Il dump contiene più profili aziendali InvoiceX; selezionare un profilo univoco.");
                        }
                        profileFound[0] = true;
                        COMPANY_SETTINGS.forEach((sourceColumn, targetKey) -> {
                            String value = values.get(sourceColumn);
                            if (value != null && !value.isBlank()) profile.put(targetKey, value.trim());
                        });
                    } else if ("dati_azienda_banche".equals(table)) {
                        String iban = values.get("cc_iban");
                        if (iban != null && !iban.isBlank()) bankAccounts.add(iban.trim());
                    } else if ("codici_iva".equals(table)) {
                        String rate = values.get("percentuale");
                        if (rate != null && !rate.isBlank()) {
                            BigDecimal value = new BigDecimal(rate.trim().replace(',', '.'));
                            if (value.signum() > 0 && value.compareTo(BigDecimal.valueOf(100)) <= 0) {
                                vatRates.add(value.stripTrailingZeros());
                            }
                        }
                    }
                }
            });
        }

        if (bankAccounts.size() == 1) {
            profile.putIfAbsent("azienda.iban", bankAccounts.iterator().next());
        }
        if (!vatRates.isEmpty()) {
            List<BigDecimal> sortedRates = vatRates.stream()
                    .sorted(Comparator.reverseOrder()).toList();
            String rates = String.join(";", sortedRates.stream()
                    .map(AliquoteIva::format).toList());
            AliquoteIva.parse(rates);
            profile.put("fatture.aliquote_iva", rates);
        }
        return Map.copyOf(profile);
    }

    private static List<List<String>> parseRows(String values) {
        List<List<String>> rows = new ArrayList<>();
        int index = 0;
        while (index < values.length()) {
            while (index < values.length()
                    && (Character.isWhitespace(values.charAt(index)) || values.charAt(index) == ',')) index++;
            if (index == values.length()) break;
            if (values.charAt(index) != '(') {
                throw new IllegalArgumentException("Formato VALUES InvoiceX non supportato.");
            }
            int start = ++index;
            int depth = 0;
            char quote = 0;
            while (index < values.length()) {
                char current = values.charAt(index);
                if (quote != 0) {
                    if (current == '\\' && quote != '`' && index + 1 < values.length()) {
                        index += 2;
                        continue;
                    }
                    if (current == quote) {
                        if (index + 1 < values.length() && values.charAt(index + 1) == quote) {
                            index += 2;
                            continue;
                        }
                        quote = 0;
                    }
                } else if (current == '\'' || current == '"') {
                    quote = current;
                } else if (current == '`') {
                    throw new IllegalArgumentException("Identificatore inatteso nei valori InvoiceX.");
                } else if (current == '(') {
                    depth++;
                } else if (current == ')') {
                    if (depth == 0) break;
                    depth--;
                }
                index++;
            }
            if (index == values.length() || quote != 0) {
                throw new IllegalArgumentException("Riga VALUES InvoiceX incompleta.");
            }
            rows.add(splitCommaSeparated(values.substring(start, index)));
            index++;
        }
        return rows;
    }

    private static List<String> splitCommaSeparated(String text) {
        List<String> parts = new ArrayList<>();
        int start = 0;
        int depth = 0;
        char quote = 0;
        for (int index = 0; index < text.length(); index++) {
            char current = text.charAt(index);
            if (quote != 0) {
                if (current == '\\' && quote != '`' && index + 1 < text.length()) {
                    index++;
                } else if (current == quote) {
                    if (index + 1 < text.length() && text.charAt(index + 1) == quote) index++;
                    else quote = 0;
                }
            } else if (current == '\'' || current == '"' || current == '`') {
                quote = current;
            } else if (current == '(') {
                depth++;
            } else if (current == ')') {
                depth--;
            } else if (current == ',' && depth == 0) {
                parts.add(text.substring(start, index).trim());
                start = index + 1;
            }
        }
        parts.add(text.substring(start).trim());
        return parts;
    }

    private static String unquoteIdentifier(String identifier) {
        String value = identifier.trim();
        if (value.length() >= 2 && value.charAt(0) == '`' && value.charAt(value.length() - 1) == '`') {
            return value.substring(1, value.length() - 1).replace("``", "`");
        }
        return value;
    }

    private static String decodeSqlValue(String token) {
        String value = token.trim();
        if (value.equalsIgnoreCase("NULL") || value.matches("(?i)^0x[0-9a-f]*$")) return null;
        if (value.length() < 2 || (value.charAt(0) != '\'' && value.charAt(0) != '"')) {
            return value.matches("[+-]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][+-]?\\d+)?")
                    ? value : null;
        }
        char quote = value.charAt(0);
        StringBuilder decoded = new StringBuilder(value.length() - 2);
        for (int index = 1; index < value.length() - 1; index++) {
            char current = value.charAt(index);
            if (current == quote && index + 1 < value.length() - 1
                    && value.charAt(index + 1) == quote) {
                decoded.append(quote);
                index++;
            } else if (current == '\\' && index + 1 < value.length() - 1) {
                char escaped = value.charAt(++index);
                decoded.append(switch (escaped) {
                    case '0' -> '\0';
                    case 'b' -> '\b';
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 't' -> '\t';
                    case 'Z' -> '\u001a';
                    default -> escaped;
                });
            } else {
                decoded.append(current);
            }
        }
        return decoded.toString();
    }

    public record MigrationResult(List<String> importedSettings, List<String> unchangedSettings) {
        public MigrationResult {
            importedSettings = List.copyOf(importedSettings);
            unchangedSettings = List.copyOf(unchangedSettings);
        }
    }
}
