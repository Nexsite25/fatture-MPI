package com.pmi.fatture.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Properties;
import java.util.Set;

/**
 * Configurazione locale dell'applicazione (file properties in ~/.fatturazione).
 * Contiene i parametri di connessione al database e lo stato di attivazione.
 */
public final class AppConfig {

    private static final Path DIR = Path.of(System.getProperty("user.home"), ".fatturazione");
    private static final Path FILE = DIR.resolve("config.properties");
    private static final Properties P = new Properties();
    private static final Set<String> SECRET_KEYS = Set.of(
            "db.password", "smtp.password", "api.token", "api.keystore.password");

    static {
        reload();
    }

    private AppConfig() {
    }

    public static void reload() {
        P.clear();
        if (Files.exists(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) {
                P.load(in);
            } catch (IOException e) {
                throw new RuntimeException("Impossibile leggere " + FILE + ": " + e.getMessage(), e);
            }
        }
    }

    public static String get(String key, String def) {
        String value = P.getProperty(key, def);
        if (SECRET_KEYS.contains(key) && value != null && !value.equals(def)) {
            return SecretCodec.reveal(value);
        }
        return value;
    }

    public static void set(String key, String value) {
        String stored = value == null ? "" : value;
        if (SECRET_KEYS.contains(key) && !stored.isEmpty()) {
            stored = SecretCodec.protect(stored);
        }
        P.setProperty(key, stored);
        save();
    }

    public static void remove(String key) {
        P.remove(key);
        save();
    }

    public static void save() {
        try {
            Files.createDirectories(DIR);
            try (OutputStream out = Files.newOutputStream(FILE)) {
                P.store(out, "Fatture PMI - configurazione locale");
            }
            try {
                Files.setPosixFilePermissions(FILE, Set.of(
                        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } catch (UnsupportedOperationException ignored) {
                // File-system senza permessi POSIX: usa le impostazioni di sicurezza del sistema.
            }
        } catch (IOException e) {
            throw new RuntimeException("Impossibile salvare la configurazione: " + e.getMessage(), e);
        }
    }

    // --- Database ---

    public static boolean dbConfigured() {
        return "h2".equalsIgnoreCase(dbEngine()) || P.containsKey("db.host");
    }

    public static String dbEngine() {
        return get("db.engine", "mysql").trim().toLowerCase();
    }

    public static boolean isH2() {
        return "h2".equals(dbEngine());
    }

    public static String dbUrl() {
        if (isH2()) {
            Path file = DIR.resolve("data").resolve(get("db.name", "fatturazione"));
            return "jdbc:h2:" + file.toAbsolutePath()
                    + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;AUTO_SERVER=TRUE";
        }
        return "jdbc:mysql://" + get("db.host", "localhost") + ":" + get("db.port", "3306")
                + "/" + get("db.name", "fatturazione")
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome&characterEncoding=UTF-8";
    }

    public static String dbServerUrl() {
        if (isH2()) return dbUrl();
        return "jdbc:mysql://" + get("db.host", "localhost") + ":" + get("db.port", "3306")
                + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome";
    }

    public static String dbUser() {
        return get("db.user", "root");
    }

    public static String dbPassword() {
        return get("db.password", "");
    }

    public static String dbName() {
        return get("db.name", "fatturazione");
    }

    // --- Attivazione ---

    public static String activationUrl() {
        return get("activation.url", "https://licenze.example.com/api/activate");
    }

    public static boolean isActivated() {
        return "true".equals(get("activation.ok", "false"));
    }

    public static String licenseKey() {
        return get("activation.key", "");
    }

    public static void setActivated(String key) {
        P.setProperty("activation.key", key);
        P.setProperty("activation.ok", "true");
        save();
    }
}
