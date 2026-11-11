package com.pmi.fatture.service.migration;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongConsumer;
import org.sqlite.SQLiteConfig;

public final class SqlImportStrategy implements ImportStrategy {
    private Connection connection;
    private Path temporaryDump;
    private List<String> notes = List.of();
    private Map<String, String> params = Map.of();

    @Override
    public void connect(Map<String, String> connectionParams) throws Exception {
        close();
        params = Map.copyOf(connectionParams);
        String engine = required("engine").toLowerCase(java.util.Locale.ROOT);
        String database = required("database");
        if (engine.equals("sqlite")) {
            if (database.toLowerCase(java.util.Locale.ROOT).endsWith(".sql")) {
                SqlDumpLoader.Loaded loaded = SqlDumpLoader.open(Path.of(database));
                connection = loaded.connection();
                temporaryDump = loaded.file();
                notes = loaded.notes();
                return;
            }
            SQLiteConfig config = new SQLiteConfig();
            config.setReadOnly(true);
            connection = DriverManager.getConnection("jdbc:sqlite:" + database, config.toProperties());
            return;
        }
        String host = required("host");
        int port = Integer.parseInt(params.getOrDefault("port", defaultPort(engine)));
        String normalizedHost = host.toLowerCase(java.util.Locale.ROOT);
        String url = switch (engine) {
            case "mysql" -> "jdbc:mysql://" + host + ":" + port + "/" + database
                    + "?serverTimezone=Europe/Rome&characterEncoding=UTF-8&sslMode="
                    + (normalizedHost.equals("localhost") || normalizedHost.equals("127.0.0.1")
                    || normalizedHost.equals("::1") || normalizedHost.equals("[::1]")
                    ? "DISABLED" : "REQUIRED");
            case "postgresql" -> "jdbc:postgresql://" + host + ":" + port + "/" + database + "?sslmode=require";
            case "sqlserver" -> "jdbc:sqlserver://" + host + ":" + port + ";databaseName="
                    + database + ";encrypt=true";
            default -> throw new IllegalArgumentException("Tipo database SQL non supportato: " + engine);
        };
        connection = DriverManager.getConnection(url, params.getOrDefault("username", ""),
                params.getOrDefault("password", ""));
        connection.setReadOnly(true);
    }

    @Override
    public List<Map<String, Object>> extract(ImportDataset dataset, Map<String, String> fieldMapping,
                                             LongConsumer progressCallback) throws Exception {
        ensureConnected();
        String table = selectedTable(dataset);
        validateIdentifier(table);
        List<String> columns = availableFields(dataset, table);
        Map<String, String> selected = normalizeMapping(fieldMapping, columns);
        String sql = "SELECT * FROM " + table;
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Statement statement = connection.createStatement(
                ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
            statement.setFetchSize(500);
            try (ResultSet rs = statement.executeQuery(sql)) {
                long count = 0;
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (Map.Entry<String, String> mapping : selected.entrySet()) {
                        row.put(mapping.getKey(), rs.getObject(mapping.getValue()));
                    }
                    rows.add(row);
                    progressCallback.accept(++count);
                }
            }
        }
        return rows;
    }

    @Override
    public List<String> availableFields(ImportDataset dataset) throws Exception {
        ensureConnected();
        return availableFields(dataset, selectedTable(dataset));
    }

    public List<String> availableFields(ImportDataset dataset, String table) throws Exception {
        ensureConnected();
        validateIdentifier(table);
        List<String> columns = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT * FROM " + table + " WHERE 1=0")) {
            ResultSetMetaData metadata = rs.getMetaData();
            for (int i = 1; i <= metadata.getColumnCount(); i++) {
                columns.add(metadata.getColumnLabel(i));
            }
        }
        return List.copyOf(columns);
    }

    public List<String> notes() {
        return notes;
    }

    public List<String> availableTables() throws Exception {
        ensureConnected();
        List<String> tables = new ArrayList<>();
        DatabaseMetaData metadata = connection.getMetaData();
        String catalog = connection.getCatalog();
        try (ResultSet rs = metadata.getTables(catalog, null, "%", new String[]{"TABLE", "VIEW"})) {
            while (rs.next()) tables.add(rs.getString("TABLE_NAME"));
        }
        return List.copyOf(tables);
    }

    private String selectedTable(ImportDataset dataset) {
        return params.getOrDefault("table." + dataset.name(), dataset.defaultTable());
    }

    private Map<String, String> normalizeMapping(Map<String, String> mapping, List<String> columns) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String target : mapping.keySet()) {
            String source = mapping.get(target);
            if (source == null || source.isBlank()) continue;
            String match = columns.stream().filter(column -> column.equalsIgnoreCase(source))
                    .findFirst().orElseThrow(() ->
                            new IllegalArgumentException("La colonna sorgente non esiste: " + source));
            result.put(target, match);
        }
        return result;
    }

    private String required(String key) {
        String value = params.get(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Parametro mancante: " + key);
        return value.trim();
    }

    private static String defaultPort(String engine) {
        return switch (engine) {
            case "mysql" -> "3306";
            case "postgresql" -> "5432";
            case "sqlserver" -> "1433";
            default -> "";
        };
    }

    private static void validateIdentifier(String identifier) {
        if (identifier == null || !identifier.matches("[A-Za-z_][A-Za-z0-9_$.]*")) {
            throw new IllegalArgumentException("Nome tabella non valido.");
        }
    }

    private void ensureConnected() {
        if (connection == null) throw new IllegalStateException("Connessione sorgente non aperta.");
    }

    @Override
    public void close() throws Exception {
        if (connection != null) {
            connection.close();
            connection = null;
        }
        if (temporaryDump != null) {
            java.nio.file.Files.deleteIfExists(temporaryDump);
            temporaryDump = null;
        }
    }
}
