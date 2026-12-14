package com.pmi.fatture.db;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseSchemaMigrationTest {
    @Test
    void recognizesAllColumnsInNewerTableDefinitions() {
        List<String> declarations = new ArrayList<>(IntStream.rangeClosed(1, 21)
                .mapToObj(index -> "campo_" + index + " VARCHAR(40) NOT NULL DEFAULT ''")
                .toList());
        declarations.add("CONSTRAINT fk_test FOREIGN KEY (campo_1) REFERENCES altra_tabella(id)");
        String createTable = "CREATE TABLE IF NOT EXISTS test (" + String.join(", ", declarations) + ")";

        Map<String, String> columns = Database.schemaColumns(createTable);

        assertEquals(21, columns.size());
        assertTrue(columns.containsKey("campo_21"));
        assertEquals("VARCHAR(40) NOT NULL DEFAULT ''", columns.get("campo_21"));
    }

    @Test
    void parsesColumnDefinitionsWithNestedCommasAndQuotedDefaults() {
        String createTable = """
                CREATE TABLE test (
                  id BIGINT AUTO_INCREMENT PRIMARY KEY,
                  descrizione VARCHAR(250) NOT NULL DEFAULT 'uno, due',
                  prezzo DECIMAL(12,2) NOT NULL DEFAULT 0,
                  UNIQUE KEY uq_test (id, prezzo)
                )
                """;

        Map<String, String> columns = Database.schemaColumns(createTable);

        assertEquals(3, columns.size());
        assertEquals("VARCHAR(250) NOT NULL DEFAULT 'uno, due'", columns.get("descrizione"));
        assertEquals("DECIMAL(12,2) NOT NULL DEFAULT 0", columns.get("prezzo"));
    }

    @Test
    void parsesColumnDefinitionsFromTheApplicationSchema() throws IOException {
        String schema;
        try (InputStream input = DatabaseSchemaMigrationTest.class.getResourceAsStream("/schema.sql")) {
            if (input == null) throw new IOException("schema.sql non trovato.");
            schema = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }

        String[] createStatements = schema.split(";");
        int tableCount = 0;
        for (String statement : createStatements) {
            String trimmed = statement.trim();
            if (!trimmed.startsWith("CREATE TABLE")) continue;
            Map<String, String> columns = Database.schemaColumns(trimmed);
            assertTrue(!columns.isEmpty());
            tableCount++;
        }
        assertTrue(tableCount > 0);
    }
}
