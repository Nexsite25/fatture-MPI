package com.pmi.fatture.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DocumentoCommercialeTest {
    @Test
    void calculatesTotalsAndFormatsNumber() {
        DocumentoCommerciale document = new DocumentoCommerciale();
        document.setCategoria(DocumentoCommerciale.Categoria.PREVENTIVO);
        document.setTipo(DocumentoCommerciale.Tipo.VENDITA);
        document.setSerie("B");
        document.setNumero(8);
        document.setAnno(2026);
        document.setData(LocalDate.of(2026, 10, 5));
        document.getRighe().add(new RigaDocumentoCommerciale(1, 1, "Servizio",
                new BigDecimal("3.125"), new BigDecimal("2.40"),
                new BigDecimal("12.34"), new BigDecimal("22")));

        assertEquals("B/2026/008", document.numeroFormattato());
        assertEquals(new BigDecimal("6.57"), document.imponibile());
        assertEquals(new BigDecimal("1.45"), document.iva());
        assertEquals(new BigDecimal("8.02"), document.totale());
        assertFalse(document.convertito());
    }
}
