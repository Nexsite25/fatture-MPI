package com.pmi.fatture.db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Applica script versionati da {@code classpath:/db/migration/V*.sql}.
 * Ogni file viene eseguito una sola volta e registrato in {@code schema_migrations}.
 */
public final class MigrationRunner {
    private static final System.Logger LOG = System.getLogger(MigrationRunner.class.getName());

    private MigrationRunner() {
    }

    public static void apply(Connection connection) throws SQLException, IOException {
        try (Statement st = connection.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS schema_migrations (
                      version VARCHAR(64) PRIMARY KEY,
                      applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
                    )
                    """);
        }
        List<String> versions = listMigrationVersions();
        for (String version : versions) {
            if (isApplied(connection, version)) continue;
            String script = readMigration(version);
            connection.setAutoCommit(false);
            try (Statement st = connection.createStatement()) {
                for (String stmt : script.split(";")) {
                    String sql = stmt.trim();
                    if (sql.isEmpty() || sql.startsWith("--")) continue;
                    try {
                        st.execute(sql);
                    } catch (SQLException e) {
                        if (!isIgnorableSchemaError(e)) throw e;
                        LOG.log(System.Logger.Level.DEBUG, "Migration skip: " + e.getMessage());
                    }
                }
                try (PreparedStatement ps = connection.prepareStatement(
                        "INSERT INTO schema_migrations(version) VALUES (?)")) {
                    ps.setString(1, version);
                    ps.executeUpdate();
                }
                connection.commit();
                LOG.log(System.Logger.Level.INFO, "Migration applicata: " + version);
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    static List<String> listMigrationVersions() throws IOException {
        List<String> versions = new ArrayList<>();
        URL root = MigrationRunner.class.getResource("/db/migration");
        if (root == null) return versions;
        if ("file".equals(root.getProtocol())) {
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(Paths.get(root.toURI()), "V*.sql")) {
                for (Path path : stream) {
                    String name = path.getFileName().toString();
                    versions.add(name.substring(0, name.length() - 4));
                }
            } catch (Exception e) {
                throw new IOException("Impossibile elencare le migration: " + e.getMessage(), e);
            }
        } else if ("jar".equals(root.getProtocol())) {
            String spec = root.toString();
            int sep = spec.indexOf("!/");
            try (FileSystem fs = FileSystems.newFileSystem(URI.create(spec.substring(0, sep)),
                    Collections.emptyMap())) {
                Path dir = fs.getPath("/db/migration");
                try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "V*.sql")) {
                    for (Path path : stream) {
                        String name = path.getFileName().toString();
                        versions.add(name.substring(0, name.length() - 4));
                    }
                }
            } catch (Exception e) {
                throw new IOException("Impossibile elencare le migration dal JAR: " + e.getMessage(), e);
            }
        }
        Collections.sort(versions);
        return versions;
    }

    private static boolean isApplied(Connection connection, String version) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM schema_migrations WHERE version=?")) {
            ps.setString(1, version);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static boolean isIgnorableSchemaError(SQLException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        return msg.contains("duplicate column")
                || msg.contains("already exists")
                || msg.contains("duplicate key name")
                || (e.getErrorCode() == 1060) // MySQL ER_DUP_FIELDNAME
                || (e.getErrorCode() == 1061); // MySQL ER_DUP_KEYNAME
    }

    private static String readMigration(String version) throws IOException {
        String path = "/db/migration/" + version + ".sql";
        try (InputStream in = MigrationRunner.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("Migration non trovata: " + path);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                return reader.lines().collect(Collectors.joining("\n"));
            }
        }
    }
}
