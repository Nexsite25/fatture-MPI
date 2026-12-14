package com.pmi.fatture.service.fe;

import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaFattura;
import com.pmi.fatture.service.CompanyProfile;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FatturaPaValidatorTest {

    @Test
    void okConCodiceSdiEAliquota() {
        List<String> errors = FatturaPaValidator.validate(fattura(new BigDecimal("22"), ""),
                cliente("AB12345", ""), company());
        assertTrue(errors.isEmpty(), errors::toString);
    }

    @Test
    void rifiutaAliquotaZeroSenzaNatura() {
        List<String> errors = FatturaPaValidator.validate(fattura(BigDecimal.ZERO, ""),
                cliente("AB12345", ""), company());
        assertFalse(errors.isEmpty());
        assertTrue(errors.stream().anyMatch(e -> e.contains("natura IVA")));
    }

    @Test
    void rifiutaPaSenzaPec() {
        List<String> errors = FatturaPaValidator.validate(fattura(new BigDecimal("22"), ""),
                cliente("XXXXXXX", ""), company());
        assertTrue(errors.stream().anyMatch(e -> e.contains("PEC")));
    }

    private static Fattura fattura(BigDecimal aliquota, String natura) {
        Fattura f = new Fattura();
        f.setNumero(1);
        f.setAnno(2026);
        f.setData(LocalDate.of(2026, 1, 15));
        f.setClienteId(1);
        f.getRighe().add(new RigaFattura(0, 0, "Servizio", BigDecimal.ONE,
                new BigDecimal("100.00"), BigDecimal.ZERO, aliquota, natura));
        return f;
    }

    private static Cliente cliente(String codice, String pec) {
        return new Cliente(1, "Cliente SPA", "12345678901", "CSSNTE80A01H501U",
                "Via Milano 2", "20100", "Milano", "MI", "a@b.it", "", pec, codice, "IT");
    }

    private static CompanyProfile company() {
        return new CompanyProfile("Azienda SPA", "10987654321", "AZNSPA80A01H501U",
                "Via Torino 3", "10100", "Torino", "TO", "azienda@example.com", "",
                "IT60X0542811101000000123456", "azienda@pec.it", "RF01", "IT");
    }
}
