package com.pmi.fatture.db;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationRunnerTest {

    @Test
    void listsVersionedMigrationsFromClasspath() throws Exception {
        List<String> versions = MigrationRunner.listMigrationVersions();
        assertFalse(versions.isEmpty(), "Attesa almeno una migration V*.sql");
        assertTrue(versions.stream().anyMatch(v -> v.startsWith("V2")),
                "Attesa migration V2: " + versions);
        assertTrue(versions.equals(versions.stream().sorted().toList()),
                "Le migration devono essere ordinate");
    }
}
