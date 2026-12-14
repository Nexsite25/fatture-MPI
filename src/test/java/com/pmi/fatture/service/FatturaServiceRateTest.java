package com.pmi.fatture.service;

import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.RigaFattura;
import com.pmi.fatture.model.ScadenzaFattura;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FatturaServiceRateTest {

    @Test
    void validaSommaRate() {
        Fattura f = fattura();
        f.getScadenze().add(new ScadenzaFattura(0, 0, 1, LocalDate.now().plusDays(30),
                new BigDecimal("61.00"), null, ""));
        f.getScadenze().add(new ScadenzaFattura(0, 0, 2, LocalDate.now().plusDays(60),
                new BigDecimal("61.00"), null, ""));
        FatturaService.validaScadenze(f);
    }

    @Test
    void rifiutaSommaErrata() {
        Fattura f = fattura();
        f.getScadenze().add(new ScadenzaFattura(0, 0, 1, LocalDate.now().plusDays(30),
                new BigDecimal("50.00"), null, ""));
        assertThrows(IllegalArgumentException.class, () -> FatturaService.validaScadenze(f));
    }

    @Test
    void residuoConRateParziali() {
        Fattura f = fattura();
        f.getScadenze().add(new ScadenzaFattura(1, 1, 1, LocalDate.now().plusDays(30),
                new BigDecimal("61.00"), LocalDateTime.now(), ""));
        f.getScadenze().add(new ScadenzaFattura(2, 1, 2, LocalDate.now().plusDays(60),
                new BigDecimal("61.00"), null, ""));
        assertEquals(new BigDecimal("61.00"), FatturaService.residuo(f));
    }

    private static Fattura fattura() {
        Fattura f = new Fattura();
        f.setStato(Fattura.EMESSA);
        f.getRighe().add(new RigaFattura(0, 0, "Servizio", BigDecimal.ONE,
                new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("22"), ""));
        return f;
    }
}
