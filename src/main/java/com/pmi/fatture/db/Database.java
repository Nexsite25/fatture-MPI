package com.pmi.fatture.db;

import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.config.AppConfig.ServerProfile;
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
import java.util.stream.Collectors;

/**
 * Gestisce il pool di connessioni MySQL ed esegue la creazione automatica
 * del database e delle tabelle al primo avvio (schema.sql).
 */
public final class Database {

    private static volatile HikariDataSource ds;

    private Database() {
    }

    public static void init() {
        replaceDataSource(AppConfig.activeServerProfile(), false);
    }

    public static void switchServer(ServerProfile profile) {
        replaceDataSource(profile, true);
    }

    private static void replaceDataSource(ServerProfile profile, boolean persistSelection) {
        HikariDataSource candidate = createDataSource(profile);
        try {
            migrate(candidate);
        } catch (RuntimeException e) {
            candidate.close();
            throw e;
        }

        HikariDataSource previous;
        synchronized (Database.class) {
            previous = ds;
            ds = candidate;
            try {
                if (persistSelection) AppConfig.setActiveServer(profile.id());
            } catch (RuntimeException e) {
                ds = previous;
                candidate.close();
                throw e;
            }
        }
        if (previous != null) previous.close();
    }

    private static HikariDataSource createDataSource(ServerProfile profile) {
        int port;
        try {
            port = Integer.parseInt(profile.port());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("La porta del server non è valida.", e);
        }
        if (port < 1 || port > 65535
                || !profile.database().matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("Porta o nome database non valido.");
        }
        String baseUrl = "jdbc:mysql://" + profile.host() + ":" + port
                + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome";
        try (Connection c = DriverManager.getConnection(
                baseUrl, profile.user(), profile.password());
             Statement st = c.createStatement()) {
            st.execute("CREATE DATABASE IF NOT EXISTS " + profile.database()
                    + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
        } catch (SQLException e) {
            throw new RuntimeException("Connessione a MySQL non riuscita: " + e.getMessage(), e);
        }

        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl("jdbc:mysql://" + profile.host() + ":" + port + "/"
                + profile.database()
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome&characterEncoding=UTF-8");
        cfg.setUsername(profile.user());
        cfg.setPassword(profile.password());
        cfg.setMaximumPoolSize(8);
        cfg.addDataSourceProperty("cachePrepStmts", "true");
        cfg.addDataSourceProperty("prepStmtCacheSize", "250");
        cfg.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        cfg.addDataSourceProperty("useServerPrepStmts", "true");
        cfg.addDataSourceProperty("rewriteBatchedStatements", "true");
        return new HikariDataSource(cfg);
    }

    public static synchronized Connection conn() throws SQLException {
        HikariDataSource current = ds;
        if (current == null || current.isClosed()) {
            throw new SQLException("Pool database non inizializzato.");
        }
        return current.getConnection();
    }

    private static void migrate(HikariDataSource dataSource) {
        try (Connection c = dataSource.getConnection(); Statement st = c.createStatement()) {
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
            ensureColumn(c, "fatture", "emessa_il", "DATETIME NULL");
            ensureColumn(c, "fatture", "pagata_il", "DATETIME NULL");
            ensureColumn(c, "fatture", "oggetto", "VARCHAR(255) NOT NULL DEFAULT ''");
            ensureColumn(c, "fatture", "data_scadenza", "DATE NULL");
            ensureColumn(c, "fatture_fornitori", "metodo_pagamento", "VARCHAR(100) NOT NULL DEFAULT ''");
            ensureColumn(c, "fatture_fornitori", "data_scadenza", "DATE NULL");
            ensureColumn(c, "fatture_fornitori", "pagata_il", "DATE NULL");
            ensureColumn(c, "fatture_fornitori", "tipo_acquisto",
                    "ENUM('PREVISTO','ORDINE_LAVORO','FATTURA_EFFETTIVA') NOT NULL DEFAULT 'FATTURA_EFFETTIVA'");
            ensureColumn(c, "fatture_fornitori", "importo_previsto", "DECIMAL(12,2) NULL");
            ensureColumn(c, "fatture_fornitori", "riferimento_ordine_lavoro", "VARCHAR(120) NOT NULL DEFAULT ''");
            ensureColumn(c, "fatture_fornitori", "metodo_pagamento_dettaglio",
                    "VARCHAR(100) NOT NULL DEFAULT ''");
            ensureColumn(c, "fatture_fornitori", "data_effettiva_pagamento", "DATE NULL");
            ensureColumn(c, "fatture_fornitori", "stato_fatturazione",
                    "ENUM('DA_FATTURARE','FATTURATO_PARZIALE','FATTURATO') NOT NULL DEFAULT 'FATTURATO'");
            try (Statement migratePayment = c.createStatement()) {
                migratePayment.executeUpdate("""
                        UPDATE fatture_fornitori
                        SET data_effettiva_pagamento=pagata_il
                        WHERE data_effettiva_pagamento IS NULL AND pagata_il IS NOT NULL
                        """);
                migratePayment.executeUpdate("""
                        UPDATE fatture_fornitori
                        SET metodo_pagamento_dettaglio=metodo_pagamento
                        WHERE metodo_pagamento_dettaglio='' AND metodo_pagamento<>''
                        """);
            }
            ensureColumn(c, "documenti_trasporto", "destinazione_merce", "VARCHAR(255) NOT NULL DEFAULT ''");
            ensureColumn(c, "preventivi_ordini", "valido_fino_al", "DATE NULL");
            ensureColumn(c, "preventivi_ordini", "oggetto", "VARCHAR(255) NOT NULL DEFAULT ''");
            ensureColumn(c, "righe_fattura", "natura_iva", "VARCHAR(5) NOT NULL DEFAULT ''");
            ensureColumn(c, "righe_preventivi_ordini", "natura_iva", "VARCHAR(5) NOT NULL DEFAULT ''");
            ensureColumn(c, "righe_documento_trasporto", "natura_iva", "VARCHAR(5) NOT NULL DEFAULT ''");
            ensureColumn(c, "righe_nota_credito", "natura_iva", "VARCHAR(5) NOT NULL DEFAULT ''");
            ensureProvinciaLength(c);
        } catch (Exception e) {
            throw new RuntimeException("Errore nella creazione delle tabelle: " + e.getMessage(), e);
        }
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
