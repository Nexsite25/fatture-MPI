package com.pmi.fatture.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseBackupServiceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void acceptsMysqlDumpWithCommentsAndSemicolonsInsideStrings() throws IOException {
        Path backup = temporaryDirectory.resolve("backup.sql");
        Files.writeString(backup, """
                -- Dump from phpMyAdmin
                SET NAMES utf8mb4;
                CREATE TABLE `clienti` (`id` BIGINT PRIMARY KEY, `nome` TEXT);
                INSERT INTO `clienti` VALUES (1, 'Rossi; & figli'), (2, 'L''Alba');
                """);

        assertDoesNotThrow(() -> DatabaseBackupService.validateBackup(backup));
    }

    @Test
    void acceptsLegacyBackupWithTwentyColumnsAndOneDataRow() throws IOException {
        Path backup = temporaryDirectory.resolve("single-row-legacy.sql");
        String columns = java.util.stream.IntStream.rangeClosed(1, 20)
                .mapToObj(index -> "`campo_" + index + "` INT")
                .collect(java.util.stream.Collectors.joining(","));
        String values = java.util.stream.IntStream.rangeClosed(1, 20)
                .mapToObj(Integer::toString)
                .collect(java.util.stream.Collectors.joining(","));
        Files.writeString(backup, "CREATE TABLE `clienti` (" + columns + ");\n"
                + "INSERT INTO `clienti` VALUES (" + values + ");\n");

        assertDoesNotThrow(() -> DatabaseBackupService.validateBackup(backup));
    }

    @Test
    void acceptsMysqlDumpWithDelimiterAndDefinerTrigger() throws IOException {
        Path backup = temporaryDirectory.resolve("backup.sql");
        Files.writeString(backup, """
                CREATE TABLE `clienti` (`id` BIGINT PRIMARY KEY);
                DELIMITER $$
                CREATE DEFINER=`lele`@`%` TRIGGER `clienti_after_insert`
                AFTER INSERT ON `clienti` FOR EACH ROW
                BEGIN
                  SET @last_client_id = NEW.id;
                END$$
                DELIMITER ;
                INSERT INTO `clienti` VALUES (1);
                """);

        assertDoesNotThrow(() -> DatabaseBackupService.validateBackup(backup));
    }

    @Test
    void removesForeignDefinerBeforeRestoringDatabaseObjects() {
        String sql = "CREATE DEFINER=`lele`@`%` TRIGGER `test` AFTER INSERT ON `clienti` "
                + "FOR EACH ROW SET @inserted = NEW.id";

        assertEquals("CREATE TRIGGER `test` AFTER INSERT ON `clienti` "
                        + "FOR EACH ROW SET @inserted = NEW.id",
                DatabaseBackupService.removeDefiner(sql));
    }

    @Test
    void rejectsSqlStatementsOutsideTheSupportedBackupSubset() throws IOException {
        Path backup = temporaryDirectory.resolve("backup.sql");
        Files.writeString(backup, """
                CREATE TABLE `clienti` (`id` BIGINT PRIMARY KEY);
                SELECT SLEEP(10);
                """);

        assertThrows(IllegalArgumentException.class,
                () -> DatabaseBackupService.validateBackup(backup));
    }

    @Test
    void rejectsFilesWithoutTableDefinitions() throws IOException {
        Path backup = temporaryDirectory.resolve("backup.sql");
        Files.writeString(backup, "SET NAMES utf8mb4; INSERT INTO clienti VALUES (1);");

        assertThrows(IllegalArgumentException.class,
                () -> DatabaseBackupService.validateBackup(backup));
    }

    @Test
    void removesSchemaQualifiersWithoutChangingStringValues() {
        String sql = "CREATE TABLE `old_db`.`fatture` (`nota` TEXT, "
                + "CONSTRAINT `fk_cliente` FOREIGN KEY (`id`) REFERENCES `old_db`.`clienti` (`id`)) "
                + "COMMENT='old_db.example'";

        String normalized = DatabaseBackupService.normalizeTableTarget(sql);

        org.junit.jupiter.api.Assertions.assertEquals(
                "CREATE TABLE `fatture` (`nota` TEXT, "
                        + "CONSTRAINT `fk_cliente` FOREIGN KEY (`id`) REFERENCES `clienti` (`id`)) "
                        + "COMMENT='old_db.example'",
                normalized);
    }
}
