package com.pmi.fatture.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RigaFatturaFornitoreTest {
    @Test
    void calculatesDiscountedTaxableAmountAndVat() {
        RigaFatturaFornitore line = new RigaFatturaFornitore(0, 0, "Materiale",
                new BigDecimal("2.5"), new BigDecimal("100"), new BigDecimal("10"),
                new BigDecimal("22"), "");

        assertEquals(new BigDecimal("225.00"), line.imponibileRiga());
        assertEquals(new BigDecimal("49.50"), line.ivaRiga());
    }

    @Test
    void nonTaxableNatureDoesNotAddVat() {
        RigaFatturaFornitore line = new RigaFatturaFornitore(0, 0, "Operazione esente",
                BigDecimal.ONE, new BigDecimal("100"), BigDecimal.ZERO,
                BigDecimal.ZERO, "N4");

        assertEquals(new BigDecimal("100.00"), line.imponibileRiga());
        assertEquals(new BigDecimal("0.00"), line.ivaRiga());
        assertEquals("N4", line.senzaId().naturaIva());
    }
}
