package com.pmi.fatture.service;

import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.db.DatabaseBackupService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Backup automatico giornaliero con retention configurabile.
 * Attivo se {@code backup.auto.enabled=true} (default true).
 */
public final class BackupScheduler {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ISO_LOCAL_DATE;
    private static ScheduledExecutorService executor;
    private static final System.Logger LOG = System.getLogger(BackupScheduler.class.getName());

    private BackupScheduler() {
    }

    public static synchronized void startIfEnabled() {
        if (executor != null) return;
        if (!Boolean.parseBoolean(AppConfig.get("backup.auto.enabled", "true"))) return;
        executor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "fatturazione-backup");
            t.setDaemon(true);
            return t;
        });
        executor.scheduleAtFixedRate(BackupScheduler::safeRun, 2, 60, TimeUnit.MINUTES);
        LOG.log(System.Logger.Level.INFO, "Scheduler backup automatico avviato.");
    }

    public static synchronized void stop() {
        if (executor == null) return;
        executor.shutdownNow();
        executor = null;
    }

    private static void safeRun() {
        try {
            runOnce();
        } catch (Exception e) {
            LOG.log(System.Logger.Level.WARNING, "Backup automatico non riuscito: " + e.getMessage(), e);
        }
    }

    static void runOnce() throws IOException, SQLException {
        Path dir = DatabaseBackupService.backupDirectory();
        Files.createDirectories(dir);
        String today = LocalDate.now().format(DAY);
        String marker = "auto-" + today;
        try (Stream<Path> existing = Files.list(dir)) {
            boolean alreadyDone = existing
                    .map(path -> path.getFileName().toString())
                    .anyMatch(name -> name.contains(marker));
            if (alreadyDone) {
                prune(dir);
                return;
            }
        }
        String filename = "auto-" + today + "-"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HHmmss")) + ".sql";
        DatabaseBackupService.createBackup(dir.resolve(filename));
        AppConfig.set("backup.auto.last", LocalDateTime.now().toString());
        prune(dir);
    }

    private static void prune(Path dir) throws IOException {
        int keep = 14;
        try {
            keep = Math.max(1, Integer.parseInt(AppConfig.get("backup.auto.retain", "14")));
        } catch (NumberFormatException ignored) {
            // default
        }
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(path -> path.getFileName().toString().startsWith("auto-")
                            && path.getFileName().toString().endsWith(".sql"))
                    .sorted(Comparator.comparing(BackupScheduler::lastModified).reversed())
                    .skip(keep)
                    .forEach(path -> {
                        try {
                            Files.deleteIfExists(path);
                        } catch (IOException e) {
                            LOG.log(System.Logger.Level.WARNING, "Impossibile eliminare backup: " + path);
                        }
                    });
        }
    }

    private static long lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException e) {
            return 0L;
        }
    }
}
