package com.pmi.fatture.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NaturaIvaTest {
    @Test
    void recognizesUpdatedItalianNatureCodes() {
        assertEquals(NaturaIva.N2_1, NaturaIva.daCodice("N2.1"));
        assertEquals(NaturaIva.N3_6, NaturaIva.daCodice("N3.6"));
        assertEquals(NaturaIva.N6_9, NaturaIva.daCodice("N6.9"));
        assertThrows(IllegalArgumentException.class, () -> NaturaIva.daCodice("N8"));
    }

    @Test
    void nonTaxableNatureDoesNotAddVatAndIsPreservedOnCopy() {
        RigaDocumentoTrasporto line = new RigaDocumentoTrasporto(1, 2, "Servizio",
                BigDecimal.ONE, new BigDecimal("100"), BigDecimal.ZERO,
                BigDecimal.ZERO, "N4");

        assertEquals(new BigDecimal("0.00"), line.ivaRiga());
        assertEquals("N4", line.senzaId().naturaIva());
        assertEquals("0% N4", NaturaIva.etichettaAliquota(line.aliquotaIva(), line.naturaIva()));
    }

    @Test
    void taxableNatureUsesTheConfiguredLineRate() {
        RigaFattura line = new RigaFattura(0, 0, "Prodotto", BigDecimal.ONE,
                new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("10"));

        assertEquals(new BigDecimal("10.00"), line.ivaRiga());
        assertEquals("10%", NaturaIva.etichettaAliquota(line.aliquotaIva(), line.naturaIva()));
    }
}
