package com.pmi.fatture.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RigaDocumentoTrasportoTest {
    @Test
    void matchesInvoiceLineRoundingForTaxableAndVat() {
        RigaDocumentoTrasporto deliveryLine = new RigaDocumentoTrasporto(
                1, 1, "Servizio", new BigDecimal("3.125"), new BigDecimal("2.40"),
                new BigDecimal("12.34"), new BigDecimal("22"));
        RigaFattura invoiceLine = new RigaFattura(1, 1, deliveryLine.descrizione(),
                deliveryLine.quantita(), deliveryLine.prezzoUnitario(),
                deliveryLine.scontoPercentuale(), deliveryLine.aliquotaIva());

        assertEquals(invoiceLine.imponibileRiga(), deliveryLine.imponibileRiga());
        assertEquals(invoiceLine.ivaRiga(), deliveryLine.ivaRiga());
        assertEquals(new BigDecimal("6.57"), deliveryLine.imponibileRiga());
        assertEquals(new BigDecimal("1.45"), deliveryLine.ivaRiga());
    }
}
