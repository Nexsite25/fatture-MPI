package com.pmi.fatture.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class InvoiceXMigrationServiceTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void mapsIndependentCompanySettingsAndIgnoresBinaryAndDocumentRows() throws IOException {
        Path dump = temporaryDirectory.resolve("invoicex.sql");
        Files.writeString(dump, """
                INSERT INTO `source_db`.`dati_azienda` (`ragione_sociale`, `localita`, `piva`, `logo`)
                VALUES ('Azienda; uno', 'Roma', 'IT123', 0x1234);
                INSERT INTO `source_db`.`dati_azienda_banche` (`id`, `cc_iban`)
                VALUES (1, 'IT0000000000000000000000000');
                INSERT INTO `source_db`.`codici_iva` (`codice`, `percentuale`)
                VALUES ('22', 22.00), ('10', 10.00), ('N2', 0.00);
                INSERT INTO `source_db`.`test_fatt_acquisto` (`id`) VALUES (1);
                """);

        Map<String, String> settings = InvoiceXMigrationService.readCompanySettings(dump);

        assertEquals("Azienda; uno", settings.get("azienda.ragione_sociale"));
        assertEquals("Roma", settings.get("azienda.citta"));
        assertEquals("IT123", settings.get("azienda.piva"));
        assertEquals("IT0000000000000000000000000", settings.get("azienda.iban"));
        assertEquals("22;10", settings.get("fatture.aliquote_iva"));
        assertFalse(settings.containsKey("azienda.logo"));
    }

    @Test
    void doesNotSelectAnArbitraryIbanWhenMultipleAccountsExist() throws IOException {
        Path dump = temporaryDirectory.resolve("invoicex.sql");
        Files.writeString(dump, """
                INSERT INTO `dati_azienda` (`ragione_sociale`) VALUES ('Azienda');
                INSERT INTO `dati_azienda_banche` (`id`, `cc_iban`)
                VALUES (1, 'IT0000000000000000000000000'), (2, 'IT1111111111111111111111111');
                """);

        Map<String, String> settings = InvoiceXMigrationService.readCompanySettings(dump);

        assertFalse(settings.containsKey("azienda.iban"));
    }
}
