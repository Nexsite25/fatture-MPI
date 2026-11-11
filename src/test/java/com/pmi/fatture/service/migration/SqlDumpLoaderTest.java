package com.pmi.fatture.service.migration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlDumpLoaderTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void opensPhpMyAdminDumpAndRebuildsMissingInvoiceHeader() throws Exception {
        Path dump = temporaryDirectory.resolve("archivio.sql");
        Files.writeString(dump, """
                DELIMITER $$
                CREATE FUNCTION calcola() RETURNS INT BEGIN RETURN 1; END$$
                DELIMITER ;
                CREATE TABLE `clienti` (
                  `id` bigint NOT NULL,
                  `ragione_sociale` varchar(150) NOT NULL,
                  `piva` varchar(20) NOT NULL DEFAULT '',
                  `cf` varchar(20) NOT NULL DEFAULT '',
                  `indirizzo` varchar(150) NOT NULL DEFAULT '',
                  `cap` varchar(10) NOT NULL DEFAULT '',
                  `citta` varchar(100) NOT NULL DEFAULT '',
                  `provincia` varchar(50) NOT NULL DEFAULT '',
                  `email` varchar(120) NOT NULL DEFAULT '',
                  `telefono` varchar(30) NOT NULL DEFAULT ''
                ) ENGINE=InnoDB;
                CREATE TABLE `fatture` (
                  `id` bigint NOT NULL,
                  `numero` int NOT NULL,
                  `anno` int NOT NULL,
                  `data` date NOT NULL,
                  `oggetto` varchar(255) NOT NULL DEFAULT '',
                  `cliente_id` bigint NOT NULL,
                  `stato` varchar(15) NOT NULL DEFAULT 'EMESSA',
                  `pagamento` varchar(100) NOT NULL DEFAULT '',
                  `note` varchar(500) NOT NULL DEFAULT ''
                ) ENGINE=InnoDB;
                CREATE TABLE `righ_fatt` (
                  `id` int NOT NULL,
                  `id_padre` int NOT NULL,
                  `numero` int NOT NULL,
                  `anno` int NOT NULL,
                  `descrizione` text,
                  `quantita` decimal(15,5),
                  `prezzo` decimal(15,5),
                  `iva` char(3),
                  `sconto1` decimal(5,2),
                  `ts` timestamp NULL
                ) ENGINE=InnoDB;
                INSERT INTO `righ_fatt` (`id`, `id_padre`, `numero`, `anno`, `descrizione`, `quantita`, `prezzo`, `iva`, `sconto1`, `ts`) VALUES
                (1, 9, 4, 2017, 'Posa impianto l\\'asilo', 2.00000, 30.00000, '22', 0.00, '2017-02-20 16:38:22');
                """, StandardCharsets.UTF_8);

        try (SqlImportStrategy strategy = new SqlImportStrategy()) {
            strategy.connect(Map.of("engine", "sqlite", "database", dump.toString()));
            assertTrue(strategy.notes().stream().anyMatch(note -> note.contains("ricostruite")));
            List<Map<String, Object>> invoices = strategy.extract(ImportDataset.FATTURE_VENDITA,
                    Map.of("external_id", "id", "numero", "numero", "anno", "anno", "data", "data",
                            "oggetto", "oggetto", "cliente_external_id", "cliente_id"), ignored -> { });
            List<Map<String, Object>> lines = strategy.extract(ImportDataset.RIGHE_VENDITA,
                    Map.of("fattura_external_id", "fattura_id", "descrizione", "descrizione",
                            "prezzo_unitario", "prezzo_unitario"), ignored -> { });
            assertEquals(1, invoices.size());
            assertEquals(4, ((Number) invoices.getFirst().get("numero")).intValue());
            assertEquals("Posa impianto l'asilo", lines.getFirst().get("descrizione"));
            assertFalse(strategy.availableTables().isEmpty());
        }
    }

    @Test
    void readsCustomerNameFromInvoiceXSnapshot() {
        byte[] key = "ragione_sociale".getBytes(StandardCharsets.US_ASCII);
        byte[] value = "ACME SRL".getBytes(StandardCharsets.US_ASCII);
        byte[] data = new byte[key.length + value.length + 2];
        data[0] = (byte) key.length;
        System.arraycopy(key, 0, data, 1, key.length);
        data[key.length + 1] = (byte) value.length;
        System.arraycopy(value, 0, data, key.length + 2, value.length);
        assertEquals("ACME SRL", InvoiceXArchive.partyName(data));
    }
}
