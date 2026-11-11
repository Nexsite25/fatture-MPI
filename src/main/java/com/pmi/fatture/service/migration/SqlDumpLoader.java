package com.pmi.fatture.service.migration;

import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Apre un dump phpMyAdmin/MariaDB in un database SQLite temporaneo.
 * Istruzioni non traducibili (routine, privilegi, opzioni di sessione) vengono saltate.
 */
public final class SqlDumpLoader {
    private static final Pattern CREATE_NAME = Pattern.compile(
            "create\\s+table\\s+(?:if\\s+not\\s+exists\\s+)?[`\"]?([A-Za-z0-9_]+)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern INSERT_NAME = Pattern.compile(
            "insert\\s+into\\s+[`\"]?([A-Za-z0-9_]+)", Pattern.CASE_INSENSITIVE);

    private SqlDumpLoader() {
    }

    public static Loaded open(Path sqlFile) throws Exception {
        if (!Files.isRegularFile(sqlFile)) {
            throw new IllegalArgumentException("File SQL non trovato: " + sqlFile);
        }
        Path temp = Files.createTempFile("fatturazione-dump-", ".sqlite");
        temp.toFile().deleteOnExit();
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + temp);
        List<String> notes = new ArrayList<>();
        Set<String> skippedTables = new HashSet<>();
        int executed = 0;
        int skipped = 0;
        try (Statement statement = connection.createStatement();
             BufferedReader reader = Files.newBufferedReader(sqlFile, StandardCharsets.UTF_8)) {
            statement.execute("PRAGMA foreign_keys=OFF");
            statement.execute("BEGIN");
            StringBuilder current = new StringBuilder();
            boolean quote = false;
            boolean escape = false;
            int value;
            while ((value = reader.read()) >= 0) {
                char ch = (char) value;
                if (quote) {
                    current.append(ch);
                    if (escape) {
                        escape = false;
                    } else if (ch == '\\') {
                        escape = true;
                    } else if (ch == '\'') {
                        quote = false;
                    }
                    continue;
                }
                if (ch == '\'') {
                    quote = true;
                    current.append(ch);
                    continue;
                }
                if (ch == ';') {
                    String sql = stripLeadingComments(current.toString());
                    current.setLength(0);
                    if (sql.isEmpty() || isIgnorable(sql)) {
                        skipped++;
                        continue;
                    }
                    String translated = translate(sql);
                    if (translated == null) {
                        skipped++;
                        rememberSkippedTable(sql, skippedTables);
                        continue;
                    }
                    Matcher insert = INSERT_NAME.matcher(translated);
                    if (insert.find() && skippedTables.contains(insert.group(1).toLowerCase(Locale.ROOT))) {
                        skipped++;
                        continue;
                    }
                    try {
                        statement.execute(translated);
                        executed++;
                        if (executed % 200 == 0) statement.execute("COMMIT");
                        if (executed % 200 == 0) statement.execute("BEGIN");
                    } catch (SQLException ex) {
                        skipped++;
                        rememberSkippedTable(sql, skippedTables);
                        if (notes.size() < 12) {
                            notes.add("Istruzione saltata (" + tableOf(sql) + "): " + shortMessage(ex));
                        }
                    }
                } else if (ch != '\uFEFF') {
                    current.append(ch);
                }
            }
            statement.execute("COMMIT");
        } catch (Exception ex) {
            connection.close();
            Files.deleteIfExists(temp);
            throw ex;
        }
        notes.add(0, "Dump letto: " + executed + " istruzioni applicate, " + skipped + " saltate.");
        try {
            InvoiceXArchive.complete(connection, sqlFile, notes);
        } catch (RuntimeException ex) {
            connection.close();
            Files.deleteIfExists(temp);
            throw ex;
        }
        return new Loaded(connection, temp, List.copyOf(notes));
    }

    private static void rememberSkippedTable(String sql, Set<String> skippedTables) {
        Matcher create = CREATE_NAME.matcher(sql);
        if (create.find()) skippedTables.add(create.group(1).toLowerCase(Locale.ROOT));
    }

    private static String tableOf(String sql) {
        Matcher matcher = CREATE_NAME.matcher(sql);
        if (matcher.find()) return matcher.group(1);
        matcher = INSERT_NAME.matcher(sql);
        return matcher.find() ? matcher.group(1) : "istruzione";
    }

    private static String shortMessage(SQLException ex) {
        String message = ex.getMessage() == null ? "errore SQL" : ex.getMessage();
        return message.length() > 180 ? message.substring(0, 180) : message;
    }

    static String stripLeadingComments(String sql) {
        String current = sql.strip();
        while (current.startsWith("--") || current.startsWith("#") || current.startsWith("/*")) {
            if (current.startsWith("/*")) {
                int end = current.indexOf("*/");
                current = (end < 0 ? "" : current.substring(end + 2)).strip();
            } else {
                int newline = current.indexOf('\n');
                current = (newline < 0 ? "" : current.substring(newline + 1)).strip();
            }
        }
        return current;
    }

    static boolean isIgnorable(String sql) {
        String normalized = sql.replaceAll("(?s)/\\*.*?\\*/", " ").stripLeading().toLowerCase(Locale.ROOT);
        return normalized.isBlank()
                || normalized.startsWith("--")
                || normalized.startsWith("set ")
                || normalized.startsWith("start transaction")
                || normalized.startsWith("begin")
                || normalized.startsWith("commit")
                || normalized.startsWith("rollback")
                || normalized.startsWith("lock ")
                || normalized.startsWith("unlock ")
                || normalized.startsWith("delimiter")
                || normalized.startsWith("use ")
                || normalized.startsWith("create database")
                || normalized.startsWith("create definer")
                || normalized.startsWith("create function")
                || normalized.startsWith("create procedure")
                || normalized.startsWith("create trigger")
                || normalized.startsWith("create view")
                || normalized.startsWith("alter ")
                || normalized.startsWith("drop ");
    }

    static String translate(String sql) {
        String trimmed = sql.strip();
        String head = trimmed.toLowerCase(Locale.ROOT);
        if (head.startsWith("create table")) return translateCreate(trimmed);
        if (head.startsWith("insert into")) return translateInsert(trimmed);
        return null;
    }

    private static String translateCreate(String sql) {
        Matcher name = CREATE_NAME.matcher(sql);
        if (!name.find()) return null;
        int open = sql.indexOf('(', name.end());
        int close = sql.lastIndexOf(')');
        if (open < 0 || close < open) return null;
        List<String> columns = splitColumns(sql.substring(open + 1, close));
        List<String> kept = new ArrayList<>();
        for (String column : columns) {
            String rewritten = rewriteColumn(column.strip());
            if (rewritten != null && !rewritten.isBlank()) kept.add(rewritten);
        }
        if (kept.isEmpty()) return null;
        return "CREATE TABLE IF NOT EXISTS " + name.group(1) + " (" + String.join(", ", kept) + ")";
    }

    private static List<String> splitColumns(String body) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;
        boolean quote = false;
        for (int i = 0; i < body.length(); i++) {
            char ch = body.charAt(i);
            if (ch == '\'' && (i == 0 || body.charAt(i - 1) != '\\')) quote = !quote;
            if (!quote && ch == '(') depth++;
            if (!quote && ch == ')') depth--;
            if (!quote && depth == 0 && ch == ',') {
                parts.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        if (!current.isEmpty()) parts.add(current.toString());
        return parts;
    }

    private static String rewriteColumn(String column) {
        String lower = column.toLowerCase(Locale.ROOT).strip();
        if (lower.startsWith("key ") || lower.startsWith("unique key") || lower.startsWith("constraint ")
                || lower.startsWith("index ") || lower.startsWith("fulltext ") || lower.startsWith("spatial ")
                || lower.startsWith("primary key")) {
            if (lower.startsWith("primary key")) {
                return column.replace("`", "");
            }
            if (lower.startsWith("unique key")) {
                int open = column.indexOf('(');
                int close = column.lastIndexOf(')');
                if (open > 0 && close > open) return "UNIQUE " + column.substring(open, close + 1).replace("`", "");
            }
            return null;
        }
        String name = column.strip();
        if (name.startsWith("`")) {
            int end = name.indexOf('`', 1);
            if (end > 1) name = name.substring(1, end) + name.substring(end + 1);
        }
        name = name.replace("`", "");
        name = name.replaceAll("(?i)\\b(tiny|small|medium|big)?int\\s*\\(\\d+\\)", "INTEGER");
        name = name.replaceAll("(?i)\\b(decimal|numeric|float|double|real)(\\s*\\(\\d+\\s*,\\s*\\d+\\))?", "REAL");
        name = name.replaceAll("(?i)\\b(date|datetime|timestamp|time|year)\\b", "TEXT");
        name = name.replaceAll("(?i)\\b(varchar|char|tinytext|mediumtext|longtext|text|enum|set|json)\\s*\\([^)]*\\)", "TEXT");
        name = name.replaceAll("(?i)\\b(varchar|char|tinytext|mediumtext|longtext|text|enum|set|json)\\b", "TEXT");
        name = name.replaceAll("(?i)\\b(blob|tinyblob|mediumblob|longblob|binary|varbinary)(\\s*\\([^)]*\\))?", "BLOB");
        name = name.replaceAll("(?i)\\b(unsigned|zerofill|auto_increment)\\b", "");
        name = name.replaceAll("(?i)\\s+character\\s+set\\s+\\S+", "");
        name = name.replaceAll("(?i)\\s+collate\\s+\\S+", "");
        name = name.replaceAll("(?i)\\s+comment\\s+'(?:\\\\'|[^'])*'", "");
        name = name.replaceAll("(?i)\\s+on\\s+update\\s+current_timestamp\\s*\\(\\s*\\)", "");
        name = name.replaceAll("(?i)default\\s+current_timestamp\\s*\\(\\s*\\)", "DEFAULT NULL");
        name = name.replaceAll("(?i)default\\s+'0000-00-00(?: 00:00:00)?'", "DEFAULT NULL");
        return name.replaceAll("\\s+", " ").strip();
    }

    private static String translateInsert(String sql) {
        StringBuilder out = new StringBuilder(sql.length());
        boolean quote = false;
        for (int i = 0; i < sql.length(); i++) {
            char ch = sql.charAt(i);
            if (!quote) {
                if (ch == '`') continue;
                if (ch == '\'') quote = true;
                out.append(ch);
                continue;
            }
            if (ch == '\\' && i + 1 < sql.length()) {
                char next = sql.charAt(i + 1);
                switch (next) {
                    case '\'' -> out.append("''");
                    case '\\' , '"' -> out.append(next);
                    case 'n' -> out.append('\n');
                    case 'r' -> out.append('\r');
                    case 't' -> out.append('\t');
                    case '0' -> out.append('\0');
                    default -> out.append(next);
                }
                i++;
                continue;
            }
            if (ch == '\'') {
                if (i + 1 < sql.length() && sql.charAt(i + 1) == '\'') {
                    out.append("''");
                    i++;
                    continue;
                }
                quote = false;
            }
            out.append(ch);
        }
        return out.toString();
    }

    public record Loaded(Connection connection, Path file, List<String> notes) implements AutoCloseable {
        @Override
        public void close() throws Exception {
            connection.close();
            Files.deleteIfExists(file);
        }
    }
}
