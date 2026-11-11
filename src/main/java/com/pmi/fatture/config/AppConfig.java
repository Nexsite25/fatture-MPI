package com.pmi.fatture.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

/**
 * Configurazione locale dell'applicazione (file properties in ~/.fatturazione).
 * Contiene i parametri di connessione al database e lo stato di attivazione.
 */
public final class AppConfig {

    private static final Path DIR = Path.of(System.getProperty("user.home"), ".fatturazione");
    private static final Path FILE = DIR.resolve("config.properties");
    private static final Properties P = new Properties();

    static {
        reload();
    }

    private AppConfig() {
    }

    public static synchronized void reload() {
        P.clear();
        if (Files.exists(FILE)) {
            try (InputStream in = Files.newInputStream(FILE)) {
                P.load(in);
            } catch (IOException e) {
                throw new RuntimeException("Impossibile leggere " + FILE + ": " + e.getMessage(), e);
            }
        }
    }

    public static synchronized String get(String key, String def) {
        return P.getProperty(key, def);
    }

    public static synchronized void set(String key, String value) {
        P.setProperty(key, value);
        save();
    }

    public static synchronized void remove(String key) {
        P.remove(key);
        save();
    }

    public static synchronized void save() {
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

    public static synchronized boolean dbConfigured() {
        return P.containsKey("db.host");
    }

    public static String dbUrl() {
        return "jdbc:mysql://" + get("db.host", "localhost") + ":" + get("db.port", "3306")
                + "/" + get("db.name", "fatturazione")
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome&characterEncoding=UTF-8";
    }

    public static String dbServerUrl() {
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

    public record ServerProfile(String id, String name, String host, String port,
                                String database, String user, String password) {
        public ServerProfile {
            if (id == null || id.isBlank() || name == null || name.isBlank()
                    || host == null || host.isBlank() || port == null || port.isBlank()
                    || database == null || database.isBlank() || user == null || password == null) {
                throw new IllegalArgumentException("Profilo server incompleto.");
            }
        }

        public static ServerProfile create(String name, String host, String port,
                                           String database, String user, String password) {
            return new ServerProfile(UUID.randomUUID().toString(), name.trim(), host.trim(),
                    port.trim(), database.trim(), user.trim(), password);
        }
    }

    public static synchronized List<ServerProfile> serverProfiles() {
        int count = parseCount(P.getProperty("server.count"));
        List<ServerProfile> profiles = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            String prefix = "server." + i + ".";
            profiles.add(new ServerProfile(P.getProperty(prefix + "id", "server-" + i),
                    P.getProperty(prefix + "name", "Server " + i),
                    P.getProperty(prefix + "host", "localhost"),
                    P.getProperty(prefix + "port", "3306"),
                    P.getProperty(prefix + "database", "fatturazione"),
                    P.getProperty(prefix + "user", "root"),
                    P.getProperty(prefix + "password", "")));
        }
        return List.copyOf(profiles);
    }

    public static synchronized ServerProfile activeServerProfile() {
        List<ServerProfile> profiles = serverProfiles();
        if (!profiles.isEmpty()) {
            int current = parseCount(P.getProperty("server.current"));
            if (current < 1 || current > profiles.size()) current = 1;
            return profiles.get(current - 1);
        }
        return new ServerProfile("legacy", "Server corrente", get("db.host", "localhost"),
                get("db.port", "3306"), get("db.name", "fatturazione"),
                get("db.user", "root"), get("db.password", ""));
    }

    public static synchronized void saveServerProfiles(List<ServerProfile> profiles, String activeId) {
        if (profiles == null || profiles.isEmpty()) {
            throw new IllegalArgumentException("Configurare almeno un server.");
        }
        int activeIndex = -1;
        for (int i = 0; i < profiles.size(); i++) {
            ServerProfile profile = profiles.get(i);
            if (profile.id().equals(activeId)) activeIndex = i + 1;
            if (profiles.subList(0, i).stream().anyMatch(previous -> previous.id().equals(profile.id()))) {
                throw new IllegalArgumentException("Gli identificativi dei profili server devono essere univoci.");
            }
        }
        if (activeIndex < 1) throw new IllegalArgumentException("Selezionare un server attivo.");

        Properties previous = (Properties) P.clone();
        try {
            for (int i = 0; i < profiles.size(); i++) {
                ServerProfile profile = profiles.get(i);
                String prefix = "server." + (i + 1) + ".";
                P.setProperty(prefix + "id", profile.id());
                P.setProperty(prefix + "name", profile.name());
                P.setProperty(prefix + "host", profile.host());
                P.setProperty(prefix + "port", profile.port());
                P.setProperty(prefix + "database", profile.database());
                P.setProperty(prefix + "user", profile.user());
                P.setProperty(prefix + "password", profile.password());
            }
            int oldCount = parseCount(P.getProperty("server.count"));
            for (int i = profiles.size() + 1; i <= oldCount; i++) {
                String prefix = "server." + i + ".";
                for (String field : List.of("id", "name", "host", "port", "database", "user", "password")) {
                    P.remove(prefix + field);
                }
            }
            ServerProfile active = profiles.get(activeIndex - 1);
            P.setProperty("server.count", Integer.toString(profiles.size()));
            P.setProperty("server.current", Integer.toString(activeIndex));
            P.setProperty("db.host", active.host());
            P.setProperty("db.port", active.port());
            P.setProperty("db.name", active.database());
            P.setProperty("db.user", active.user());
            P.setProperty("db.password", active.password());
            save();
        } catch (RuntimeException e) {
            P.clear();
            P.putAll(previous);
            throw e;
        }
    }

    public static synchronized void setActiveServer(String activeId) {
        List<ServerProfile> profiles = serverProfiles();
        for (int i = 0; i < profiles.size(); i++) {
            if (profiles.get(i).id().equals(activeId)) {
                ServerProfile active = profiles.get(i);
                Properties previous = (Properties) P.clone();
                try {
                    P.setProperty("server.current", Integer.toString(i + 1));
                    P.setProperty("db.host", active.host());
                    P.setProperty("db.port", active.port());
                    P.setProperty("db.name", active.database());
                    P.setProperty("db.user", active.user());
                    P.setProperty("db.password", active.password());
                    save();
                } catch (RuntimeException e) {
                    P.clear();
                    P.putAll(previous);
                    throw e;
                }
                return;
            }
        }
        throw new IllegalArgumentException("Profilo server attivo non trovato.");
    }

    private static int parseCount(String value) {
        if (value == null) return 0;
        try {
            int count = Integer.parseInt(value);
            if (count < 0) throw new NumberFormatException();
            return count;
        } catch (NumberFormatException ignored) {
            throw new IllegalStateException("Numero di profili server non valido: " + value);
        }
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
