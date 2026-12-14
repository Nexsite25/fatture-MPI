package com.pmi.fatture.db;

import com.pmi.fatture.config.AppConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Gestisce il pool di connessioni MySQL ed esegue la creazione automatica
 * del database e delle tabelle al primo avvio (schema.sql).
 */
public final class Database {

    private static HikariDataSource ds;

    private Database() {
    }

    public static void init() {
        if (!AppConfig.isH2()) {
            try (Connection c = DriverManager.getConnection(
                    AppConfig.dbServerUrl(), AppConfig.dbUser(), AppConfig.dbPassword());
                 Statement st = c.createStatement()) {
                st.execute("CREATE DATABASE IF NOT EXISTS " + AppConfig.dbName()
                        + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            } catch (SQLException e) {
                throw new RuntimeException("Connessione a MySQL non riuscita: " + e.getMessage(), e);
            }
        }

        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(AppConfig.dbUrl());
        cfg.setUsername(AppConfig.isH2() ? "sa" : AppConfig.dbUser());
        cfg.setPassword(AppConfig.isH2() ? "" : AppConfig.dbPassword());
        cfg.setMaximumPoolSize(AppConfig.isH2() ? 4 : 8);
        if (AppConfig.isH2()) {
            cfg.setDriverClassName("org.h2.Driver");
        }
        ds = new HikariDataSource(cfg);

        migrate();
    }

    public static Connection conn() throws SQLException {
        return ds.getConnection();
    }

    static void migrate() {
        try (Connection c = conn(); Statement st = c.createStatement()) {
            InputStream schema = Database.class.getResourceAsStream("/schema.sql");
            if (schema == null) {
                throw new IllegalStateException("Risorsa schema.sql non trovata.");
            }
            String script;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(schema, StandardCharsets.UTF_8))) {
                script = reader.lines().collect(Collectors.joining("\n"));
            }
            for (String stmt : script.split(";")) {
                String s = stmt.trim();
                if (!s.isEmpty()) st.execute(s);
            }
            ensureSchemaColumns(c, script);
            ensureColumn(c, "fatture", "emessa_il", "DATETIME NULL");
            ensureColumn(c, "fatture", "pagata_il", "DATETIME NULL");
            ensureColumn(c, "fatture", "oggetto", "VARCHAR(255) NOT NULL DEFAULT ''");
            ensureColumn(c, "fatture", "data_scadenza", "DATE NULL");
            ensureColumn(c, "fatture_fornitori", "metodo_pagamento", "VARCHAR(100) NOT NULL DEFAULT ''");
            ensureColumn(c, "fatture_fornitori", "data_scadenza", "DATE NULL");
            ensureColumn(c, "fatture_fornitori", "pagata_il", "DATE NULL");
            ensureColumn(c, "documenti_trasporto", "destinazione_merce", "VARCHAR(255) NOT NULL DEFAULT ''");
            ensureColumn(c, "preventivi_ordini", "valido_fino_al", "DATE NULL");
            ensureColumn(c, "preventivi_ordini", "oggetto", "VARCHAR(255) NOT NULL DEFAULT ''");
            ensureColumn(c, "righe_fattura", "natura_iva", "VARCHAR(5) NOT NULL DEFAULT ''");
            ensureColumn(c, "righe_preventivi_ordini", "natura_iva", "VARCHAR(5) NOT NULL DEFAULT ''");
            ensureColumn(c, "righe_documento_trasporto", "natura_iva", "VARCHAR(5) NOT NULL DEFAULT ''");
            ensureColumn(c, "righe_nota_credito", "natura_iva", "VARCHAR(5) NOT NULL DEFAULT ''");
            ensureProvinciaLength(c);
            MigrationRunner.apply(c);
        } catch (Exception e) {
            throw new RuntimeException("Errore nella creazione delle tabelle: " + e.getMessage(), e);
        }
    }

    private static void ensureSchemaColumns(Connection connection, String script) throws SQLException {
        for (String statement : script.split(";")) {
            String createTable = statement.trim();
            if (!createTable.regionMatches(true, 0, "CREATE TABLE", 0, "CREATE TABLE".length())) continue;

            Matcher tableMatcher = Pattern.compile(
                    "(?is)^CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?`?([\\w]+)`?\\s*\\(")
                    .matcher(createTable);
            if (!tableMatcher.find()) continue;
            String table = tableMatcher.group(1);
            Map<String, String> declaredColumns = schemaColumns(createTable);
            Set<String> existingColumns = new LinkedHashSet<>();
            try (ResultSet columns = connection.getMetaData().getColumns(
                    connection.getCatalog(), null, table, null)) {
                while (columns.next()) existingColumns.add(
                        columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
            }

            for (Map.Entry<String, String> column : declaredColumns.entrySet()) {
                if (existingColumns.contains(column.getKey().toLowerCase(Locale.ROOT))) continue;
                String definition = column.getValue();
                if (definition.toUpperCase(Locale.ROOT).contains("PRIMARY KEY")) {
                    throw new SQLException("La tabella " + table + " non contiene la colonna chiave "
                            + column.getKey() + "; il dump non è compatibile con lo schema applicativo.");
                }
                if (hasRows(connection, table)
                        && definition.toUpperCase(Locale.ROOT).contains("NOT NULL")
                        && !definition.toUpperCase(Locale.ROOT).contains("DEFAULT")
                        && !definition.toUpperCase(Locale.ROOT).contains("AUTO_INCREMENT")) {
                    throw new SQLException("Impossibile aggiungere automaticamente la colonna obbligatoria "
                            + table + "." + column.getKey() + " ai dati esistenti: il dump non fornisce "
                            + "un valore predefinito.");
                }
                try (Statement statementToAlter = connection.createStatement()) {
                    statementToAlter.execute("ALTER TABLE " + quoteIdentifier(table) + " ADD COLUMN "
                            + quoteIdentifier(column.getKey()) + " " + definition);
                }
            }
        }
    }

    static Map<String, String> schemaColumns(String createTable) {
        Matcher tableMatcher = Pattern.compile(
                "(?is)^CREATE\\s+TABLE\\s+(?:IF\\s+NOT\\s+EXISTS\\s+)?`?[\\w]+`?\\s*\\(")
                .matcher(createTable.trim());
        if (!tableMatcher.find()) throw new IllegalArgumentException("Istruzione CREATE TABLE non valida.");

        int bodyStart = tableMatcher.end();
        int bodyEnd = matchingParenthesis(createTable, bodyStart - 1);
        if (bodyEnd < 0) throw new IllegalArgumentException("Definizione CREATE TABLE incompleta.");

        Map<String, String> columns = new LinkedHashMap<>();
        for (String declaration : splitTableDeclarations(createTable.substring(bodyStart, bodyEnd))) {
            String trimmed = declaration.trim();
            if (trimmed.isEmpty() || isTableConstraint(trimmed)) continue;
            int nameEnd;
            String name;
            if (trimmed.charAt(0) == '`') {
                nameEnd = trimmed.indexOf('`', 1);
                if (nameEnd < 0) throw new IllegalArgumentException("Nome colonna non valido.");
                name = trimmed.substring(1, nameEnd);
                nameEnd++;
            } else {
                nameEnd = 0;
                while (nameEnd < trimmed.length() && !Character.isWhitespace(trimmed.charAt(nameEnd))) {
                    nameEnd++;
                }
                name = trimmed.substring(0, nameEnd);
            }
            String definition = trimmed.substring(nameEnd).trim();
            if (definition.isEmpty()) throw new IllegalArgumentException("Definizione colonna non valida.");
            columns.put(name, definition);
        }
        return columns;
    }

    private static List<String> splitTableDeclarations(String body) {
        List<String> declarations = new ArrayList<>();
        int start = 0;
        int depth = 0;
        char quote = 0;
        for (int i = 0; i < body.length(); i++) {
            char current = body.charAt(i);
            if (quote != 0) {
                if (current == quote) {
                    if (i + 1 < body.length() && body.charAt(i + 1) == quote) {
                        i++;
                    } else {
                        quote = 0;
                    }
                } else if (current == '\\' && quote != '`' && i + 1 < body.length()) {
                    i++;
                }
            } else if (current == '\'' || current == '"' || current == '`') {
                quote = current;
            } else if (current == '(') {
                depth++;
            } else if (current == ')') {
                depth--;
            } else if (current == ',' && depth == 0) {
                declarations.add(body.substring(start, i));
                start = i + 1;
            }
        }
        declarations.add(body.substring(start));
        return declarations;
    }

    private static int matchingParenthesis(String sql, int openingParenthesis) {
        int depth = 0;
        char quote = 0;
        for (int i = openingParenthesis; i < sql.length(); i++) {
            char current = sql.charAt(i);
            if (quote != 0) {
                if (current == quote) {
                    if (i + 1 < sql.length() && sql.charAt(i + 1) == quote) {
                        i++;
                    } else {
                        quote = 0;
                    }
                } else if (current == '\\' && quote != '`' && i + 1 < sql.length()) {
                    i++;
                }
            } else if (current == '\'' || current == '"' || current == '`') {
                quote = current;
            } else if (current == '(') {
                depth++;
            } else if (current == ')' && --depth == 0) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isTableConstraint(String declaration) {
        String upper = declaration.toUpperCase(Locale.ROOT);
        return upper.startsWith("PRIMARY KEY") || upper.startsWith("UNIQUE ")
                || upper.startsWith("CONSTRAINT ") || upper.startsWith("FOREIGN KEY")
                || upper.startsWith("KEY ") || upper.startsWith("INDEX ")
                || upper.startsWith("CHECK ");
    }

    private static boolean hasRows(Connection connection, String table) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT 1 FROM " + quoteIdentifier(table) + " LIMIT 1")) {
            return result.next();
        }
    }

    private static String quoteIdentifier(String identifier) {
        return "`" + identifier.replace("`", "``") + "`";
    }

    private static void ensureColumn(Connection c, String table, String column, String definition)
            throws SQLException {
        try (ResultSet columns = c.getMetaData().getColumns(c.getCatalog(), null, table, column)) {
            if (columns.next()) return;
        }
        try (Statement st = c.createStatement()) {
            st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }

    private static void ensureProvinciaLength(Connection c) throws SQLException {
        try (ResultSet columns = c.getMetaData().getColumns(
                c.getCatalog(), null, "clienti", "provincia")) {
            if (!columns.next()) {
                throw new SQLException("Colonna clienti.provincia non trovata.");
            }
            if (columns.getInt("COLUMN_SIZE") >= 50) return;
        }
        try (Statement st = c.createStatement()) {
            st.execute("ALTER TABLE clienti MODIFY COLUMN provincia VARCHAR(50) NOT NULL DEFAULT ''");
        }
    }
}
