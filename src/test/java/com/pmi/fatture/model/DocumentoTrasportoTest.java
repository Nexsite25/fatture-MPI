package com.pmi.fatture.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DocumentoTrasportoTest {
    @Test
    void formatsNumberAndSumsTaxableRows() {
        DocumentoTrasporto ddt = new DocumentoTrasporto();
        ddt.setTipo(DocumentoTrasporto.Tipo.VENDITA);
        ddt.setSerie("B");
        ddt.setNumero(8);
        ddt.setAnno(2026);
        ddt.setData(LocalDate.of(2026, 10, 5));
        ddt.getRighe().add(new RigaDocumentoTrasporto(1, 1, "Riga 1",
                BigDecimal.ONE, new BigDecimal("10.00"), BigDecimal.ZERO, new BigDecimal("22")));
        ddt.getRighe().add(new RigaDocumentoTrasporto(2, 1, "Riga 2",
                BigDecimal.ONE, new BigDecimal("5.50"), BigDecimal.ZERO, new BigDecimal("10")));

        assertEquals("B/2026/008", ddt.numeroFormattato());
        assertEquals(new BigDecimal("15.50"), ddt.imponibile());
    }
}
