package com.pmi.fatture.db;

import com.pmi.fatture.config.AppConfig;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DatabaseBackupService {
    private static final char[] HEX_DIGITS = "0123456789ABCDEF".toCharArray();
    private static final Path BACKUP_DIRECTORY = Path.of(
            System.getProperty("user.home"), ".fatturazione", "backups");
    private static final DateTimeFormatter BACKUP_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final int MAX_STATEMENT_CHARS = 64 * 1024 * 1024;
    private static final long MAX_RESTORE_BYTES = 256L * 1024 * 1024;

    private DatabaseBackupService() {
    }

    public static String suggestedFileName() {
        return "fatturazione-backup-" + LocalDateTime.now().format(BACKUP_TIMESTAMP) + ".sql";
    }

    public static Path backupDirectory() {
        return BACKUP_DIRECTORY;
    }

    public static synchronized void createBackup(Path destination) throws IOException, SQLException {
        Path absoluteDestination = destination.toAbsolutePath().normalize();
        Path parent = absoluteDestination.getParent();
        if (parent == null) throw new IOException("Selezionare una cartella di destinazione valida.");
        Files.createDirectories(parent);
        if (parent.equals(BACKUP_DIRECTORY)) createPrivateBackupDirectory();
        Path temporary = Files.createTempFile(parent, ".fatturazione-backup-", ".sql");
        try {
            setPrivatePermissions(temporary, false);
            try (Connection connection = Database.conn();
                 BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                         Files.newOutputStream(temporary), StandardCharsets.UTF_8))) {
                connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
                connection.setAutoCommit(false);
                writer.write("SET NAMES utf8mb4;\nSET FOREIGN_KEY_CHECKS=0;\n");
                List<String> tables = tableNames(connection);
                for (String table : tables) {
                    writer.write("DROP TABLE IF EXISTS ");
                    writer.write(identifier(table));
                    writer.write(";\n");
                }
                List<String> creationOrder = tablesInDependencyOrder(connection, tables);
                for (String table : creationOrder) {
                    writeTableDefinition(connection, writer, table);
                }
                for (String table : creationOrder) {
                    writeTableData(connection, writer, table);
                }
                writer.write("SET FOREIGN_KEY_CHECKS=1;\n");
                writer.flush();
                connection.commit();
            }
            try {
                Files.move(temporary, absoluteDestination,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temporary, absoluteDestination,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | SQLException | RuntimeException e) {
            Files.deleteIfExists(temporary);
            throw e;
        }
    }

    public static synchronized Path restore(Path source) throws IOException, SQLException {
        Path absoluteSource = source.toAbsolutePath().normalize();
        if (!Files.isRegularFile(absoluteSource)) {
            throw new IOException("Il file di backup selezionato non esiste.");
        }
        validateBackup(absoluteSource);
        createPrivateBackupDirectory();
        Path safetyCopy = BACKUP_DIRECTORY.resolve(suggestedFileName());
        createBackup(safetyCopy);

        try {
            applyBackup(absoluteSource);
        } catch (Exception restoreFailure) {
            try {
                applyBackup(safetyCopy);
            } catch (Exception recoveryFailure) {
                restoreFailure.addSuppressed(recoveryFailure);
                throw new SQLException("Ripristino non riuscito e recupero automatico non completato. "
                        + "La copia di sicurezza è disponibile in " + safetyCopy + ". Dettaglio: "
                        + restoreFailure.getMessage(), restoreFailure);
            }
            throw new SQLException("Ripristino non riuscito; il database precedente è stato recuperato. "
                    + "Copia di sicurezza: " + safetyCopy + ". Dettaglio: "
                    + restoreFailure.getMessage(), restoreFailure);
        }
        return safetyCopy;
    }

    private static void applyBackup(Path source) throws IOException, SQLException {
        try (Connection connection = Database.conn();
             Statement statement = connection.createStatement()) {
            statement.execute("SET FOREIGN_KEY_CHECKS=0");
            try {
                for (String table : tableNames(connection)) {
                    statement.execute("DROP TABLE " + identifier(table));
                }
                try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
                    readStatements(reader, sql -> {
                        if (isExecutable(sql)) {
                            statement.execute(normalizeTableTarget(removeDefiner(sql)));
                        }
                    });
                }
                Database.migrate();
            } finally {
                statement.execute("SET FOREIGN_KEY_CHECKS=1");
            }
        }
    }

    public static synchronized Path restore(InputStream input) throws IOException, SQLException {
        createPrivateBackupDirectory();
        Path temporary = Files.createTempFile(BACKUP_DIRECTORY, "ripristino-", ".sql");
        try {
            setPrivatePermissions(temporary, false);
            try (var output = Files.newOutputStream(temporary)) {
                byte[] buffer = new byte[8192];
                long total = 0;
                int read;
                while ((read = input.read(buffer)) != -1) {
                    total += read;
                    if (total > MAX_RESTORE_BYTES) {
                        throw new IllegalArgumentException("Il backup supera il limite di 256 MiB.");
                    }
                    output.write(buffer, 0, read);
                }
            }
            return restore(temporary);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static void validateBackup(Path source) throws IOException {
        int[] createTableCount = {0};
        try (BufferedReader reader = Files.newBufferedReader(source, StandardCharsets.UTF_8)) {
            readStatements(reader, sql -> {
                if (isExecutable(sql)) {
                    if (sql.stripLeading().regionMatches(true, 0, "CREATE TABLE", 0, 12)) {
                        createTableCount[0]++;
                    }
                }
            });
        } catch (IllegalArgumentException e) {
            throw e;
        }
        if (createTableCount[0] == 0) {
            throw new IllegalArgumentException(
                    "Il file non contiene definizioni di tabelle supportate. Selezionare un backup SQL completo.");
        }
    }

    private static boolean isExecutable(String sql) {
        String trimmed = sql.stripLeading();
        if (trimmed.isEmpty()) return false;
        String withoutDefiner = removeDefiner(trimmed).stripLeading();
        if (startsWithKeyword(trimmed, "SET") || startsWithKeyword(trimmed, "USE")
                || startsWithKeyword(trimmed, "LOCK") || startsWithKeyword(trimmed, "UNLOCK")
                || startsWithKeyword(trimmed, "COMMIT") || startsWithKeyword(trimmed, "ROLLBACK")
                || startsWithKeyword(trimmed, "START TRANSACTION")
                || startsWithKeyword(trimmed, "CREATE DATABASE")) return false;
        if (startsWithKeyword(withoutDefiner, "CREATE TABLE")
                || startsWithKeyword(withoutDefiner, "CREATE TRIGGER")
                || startsWithKeyword(withoutDefiner, "CREATE PROCEDURE")
                || startsWithKeyword(withoutDefiner, "CREATE FUNCTION")
                || startsWithKeyword(withoutDefiner, "CREATE EVENT")
                || startsWithKeyword(trimmed, "DROP TABLE")
                || startsWithKeyword(trimmed, "INSERT INTO") || startsWithKeyword(trimmed, "REPLACE INTO")
                || startsWithKeyword(trimmed, "ALTER TABLE")) return true;
        throw new IllegalArgumentException("Il backup contiene un'istruzione SQL non supportata: "
                + trimmed.substring(0, Math.min(40, trimmed.length())).replace('\n', ' '));
    }

    private static boolean startsWithKeyword(String sql, String keyword) {
        if (!sql.regionMatches(true, 0, keyword, 0, keyword.length())) return false;
        return sql.length() == keyword.length()
                || !Character.isLetterOrDigit(sql.charAt(keyword.length()))
                && sql.charAt(keyword.length()) != '_';
    }

    static String normalizeTableTarget(String sql) {
        StringBuilder normalized = new StringBuilder(sql.length());
        for (int index = 0; index < sql.length();) {
            char current = sql.charAt(index);
            if (current == '\'' || current == '"') {
                int end = quotedTextEnd(sql, index, current);
                normalized.append(sql, index, end);
                index = end;
            } else if (current == '`') {
                int firstEnd = quotedIdentifierEnd(sql, index);
                int dot = skipWhitespace(sql, firstEnd);
                int secondStart = skipWhitespace(sql, dot + 1);
                if (dot < sql.length() && sql.charAt(dot) == '.'
                        && secondStart < sql.length() && sql.charAt(secondStart) == '`') {
                    int secondEnd = quotedIdentifierEnd(sql, secondStart);
                    normalized.append(sql, secondStart, secondEnd);
                    index = secondEnd;
                } else {
                    normalized.append(sql, index, firstEnd);
                    index = firstEnd;
                }
            } else {
                normalized.append(current);
                index++;
            }
        }
        return normalized.toString();
    }

    private static int quotedIdentifierEnd(String sql, int start) {
        int index = start + 1;
        while (index < sql.length()) {
            if (sql.charAt(index) == '`') {
                if (index + 1 < sql.length() && sql.charAt(index + 1) == '`') index += 2;
                else return index + 1;
            } else {
                index++;
            }
        }
        return sql.length();
    }

    private static int quotedTextEnd(String sql, int start, char quote) {
        int index = start + 1;
        while (index < sql.length()) {
            char current = sql.charAt(index++);
            if (current == '\\' && index < sql.length()) {
                index++;
            } else if (current == quote) {
                if (index < sql.length() && sql.charAt(index) == quote) index++;
                else return index;
            }
        }
        return sql.length();
    }

    private static int skipWhitespace(String sql, int index) {
        while (index < sql.length() && Character.isWhitespace(sql.charAt(index))) index++;
        return index;
    }

    static void readStatements(BufferedReader source, SqlConsumer consumer) throws IOException {
        StringBuilder statement = new StringBuilder();
        String delimiter = ";";
        int quote = 0;
        boolean blockComment = false;
        String line;
        boolean firstLine = true;
        while ((line = source.readLine()) != null) {
            if (firstLine) {
                firstLine = false;
                if (line.startsWith("\uFEFF")) line = line.substring(1);
            }
            if (statement.toString().isBlank() && quote == 0 && !blockComment
                    && line.matches("(?i)^\\s*DELIMITER\\s+\\S+\\s*$")) {
                delimiter = line.strip().split("\\s+", 2)[1];
                if (delimiter.length() > 16) {
                    throw new IllegalArgumentException("Il delimitatore SQL non è valido.");
                }
                continue;
            }
            for (int index = 0; index < line.length();) {
                char ch = line.charAt(index);
                if (blockComment) {
                    if (ch == '*' && index + 1 < line.length() && line.charAt(index + 1) == '/') {
                        blockComment = false;
                        index += 2;
                    } else {
                        index++;
                    }
                } else if (quote != 0) {
                    statement.append(ch);
                    index++;
                    if (ch == '\\' && quote != '`' && index < line.length()) {
                        statement.append(line.charAt(index++));
                    } else if (ch == quote) {
                        if (index < line.length() && line.charAt(index) == quote) {
                            statement.append(line.charAt(index++));
                        } else {
                            quote = 0;
                        }
                    }
                } else if (line.startsWith(delimiter, index)) {
                    sendStatement(statement, consumer);
                    index += delimiter.length();
                } else if (ch == '\'' || ch == '"' || ch == '`') {
                    quote = ch;
                    statement.append(ch);
                    index++;
                } else if (ch == '#') {
                    statement.append(' ');
                    break;
                } else if (ch == '-' && index + 1 < line.length()
                        && line.charAt(index + 1) == '-'
                        && (index + 2 == line.length()
                        || Character.isWhitespace(line.charAt(index + 2)))) {
                    statement.append(' ');
                    break;
                } else if (ch == '/' && index + 1 < line.length()
                        && line.charAt(index + 1) == '*') {
                    blockComment = true;
                    statement.append(' ');
                    index += 2;
                } else {
                    statement.append(ch);
                    index++;
                }
                if (statement.length() > MAX_STATEMENT_CHARS) {
                    throw new IllegalArgumentException(
                            "Una singola istruzione SQL supera la dimensione massima consentita.");
                }
            }
            if (statement.length() > 0) statement.append('\n');
        }
        if (quote != 0 || blockComment) throw new IllegalArgumentException("Il file SQL è incompleto o non valido.");
        sendStatement(statement, consumer);
    }

    static String removeDefiner(String sql) {
        return sql.replaceFirst("(?i)^(CREATE\\s+)DEFINER\\s*=\\s*"
                        + "(?:`[^`]*`|'[^']*'|[^\\s@]+)\\s*@\\s*"
                        + "(?:`[^`]*`|'[^']*'|[^\\s]+)\\s+",
                "$1");
    }

    private static void sendStatement(StringBuilder statement, SqlConsumer consumer) throws IOException {
        String sql = statement.toString().trim();
        statement.setLength(0);
        if (!sql.isEmpty()) {
            try {
                isExecutable(sql);
                consumer.accept(sql);
            } catch (SQLException e) {
                String detail = e.getMessage() == null ? "errore SQL non specificato" : e.getMessage();
                throw new IOException("Errore SQL durante l'importazione (codice "
                        + e.getErrorCode() + ", stato " + e.getSQLState() + "): " + detail, e);
            }
        }
    }

    private static List<String> tableNames(Connection connection) throws SQLException {
        List<String> names = new ArrayList<>();
        try (ResultSet tables = connection.getMetaData().getTables(
                AppConfig.dbName(), null, "%", new String[]{"TABLE"})) {
            while (tables.next()) names.add(tables.getString("TABLE_NAME"));
        }
        names.sort(Comparator.naturalOrder());
        return names;
    }

    private static List<String> tablesInDependencyOrder(Connection connection, List<String> tables)
            throws SQLException {
        Map<String, Set<String>> dependencies = new HashMap<>();
        for (String table : tables) {
            Set<String> referencedTables = new HashSet<>();
            try (ResultSet keys = connection.getMetaData().getImportedKeys(AppConfig.dbName(), null, table)) {
                while (keys.next()) {
                    String referenced = keys.getString("PKTABLE_NAME");
                    if (tables.contains(referenced) && !table.equals(referenced)) {
                        referencedTables.add(referenced);
                    }
                }
            }
            dependencies.put(table, referencedTables);
        }
        List<String> ordered = new ArrayList<>();
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        for (String table : tables) visitTable(table, dependencies, visiting, visited, ordered);
        return ordered;
    }

    private static void visitTable(String table, Map<String, Set<String>> dependencies,
                                   Set<String> visiting, Set<String> visited, List<String> ordered)
            throws SQLException {
        if (visited.contains(table)) return;
        if (!visiting.add(table)) {
            throw new SQLException("Le relazioni del database contengono un ciclo non supportato.");
        }
        for (String dependency : dependencies.getOrDefault(table, Set.of())) {
            visitTable(dependency, dependencies, visiting, visited, ordered);
        }
        visiting.remove(table);
        visited.add(table);
        ordered.add(table);
    }

    private static void createPrivateBackupDirectory() throws IOException {
        Files.createDirectories(BACKUP_DIRECTORY);
        setPrivatePermissions(BACKUP_DIRECTORY, true);
    }

    private static void setPrivatePermissions(Path path, boolean directory) throws IOException {
        Set<PosixFilePermission> permissions = directory
                ? Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE,
                PosixFilePermission.OWNER_EXECUTE)
                : Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
        try {
            Files.setPosixFilePermissions(path, permissions);
        } catch (UnsupportedOperationException ignored) {
            // Use the platform's default file permissions when POSIX permissions are unavailable.
        }
    }

    private static void writeTableDefinition(Connection connection, BufferedWriter writer, String table)
            throws SQLException, IOException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SHOW CREATE TABLE " + identifier(table))) {
            if (!result.next()) throw new SQLException("Impossibile leggere la definizione della tabella " + table);
            writer.write(result.getString(2));
            writer.write(";\n");
        }
    }

    private static void writeTableData(Connection connection, BufferedWriter writer, String table)
            throws SQLException, IOException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT * FROM " + identifier(table))) {
            ResultSetMetaData metadata = result.getMetaData();
            int columns = metadata.getColumnCount();
            while (result.next()) {
                writer.write("INSERT INTO ");
                writer.write(identifier(table));
                writer.write(" (");
                for (int index = 1; index <= columns; index++) {
                    if (index > 1) writer.write(", ");
                    writer.write(identifier(metadata.getColumnName(index)));
                }
                writer.write(") VALUES (");
                for (int index = 1; index <= columns; index++) {
                    if (index > 1) writer.write(", ");
                    writeValue(writer, result.getObject(index));
                }
                writer.write(");\n");
            }
        }
    }

    private static void writeValue(BufferedWriter writer, Object value) throws IOException, SQLException {
        if (value == null) {
            writer.write("NULL");
        } else if (value instanceof byte[] bytes) {
            writeHex(writer, bytes);
        } else if (value instanceof java.sql.Blob blob) {
            byte[] bytes = blob.getBytes(1, Math.toIntExact(blob.length()));
            writeHex(writer, bytes);
        } else if (value instanceof Boolean bool) {
            writer.write(bool ? "1" : "0");
        } else if (value instanceof Number) {
            writer.write(value.toString());
        } else {
            writer.write('\'');
            String text = value.toString();
            for (int index = 0; index < text.length(); index++) {
                char ch = text.charAt(index);
                switch (ch) {
                    case '\\' -> writer.write("\\\\");
                    case '\'' -> writer.write("''");
                    case '\0' -> writer.write("\\0");
                    case '\n' -> writer.write("\\n");
                    case '\r' -> writer.write("\\r");
                    case '\u001a' -> writer.write("\\Z");
                    default -> writer.write(ch);
                }
            }
            writer.write('\'');
        }
    }

    private static void writeHex(BufferedWriter writer, byte[] bytes) throws IOException {
        writer.write("0x");
        char[] chunk = new char[8192];
        for (int offset = 0; offset < bytes.length; offset += chunk.length / 2) {
            int byteCount = Math.min(chunk.length / 2, bytes.length - offset);
            for (int index = 0; index < byteCount; index++) {
                int value = bytes[offset + index] & 0xff;
                chunk[index * 2] = HEX_DIGITS[value >>> 4];
                chunk[index * 2 + 1] = HEX_DIGITS[value & 0x0f];
            }
            writer.write(chunk, 0, byteCount * 2);
        }
    }

    private static String identifier(String value) {
        return "`" + value.replace("`", "``") + "`";
    }

    @FunctionalInterface
    interface SqlConsumer {
        void accept(String statement) throws SQLException;
    }
}
