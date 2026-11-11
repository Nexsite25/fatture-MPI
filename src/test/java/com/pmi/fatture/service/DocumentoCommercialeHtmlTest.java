package com.pmi.fatture.service;

import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.model.RigaDocumentoCommerciale;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentoCommercialeHtmlTest {
    @Test
    void escapesUntrustedDocumentText() {
        DocumentoCommerciale document = new DocumentoCommerciale();
        document.setCategoria(DocumentoCommerciale.Categoria.ORDINE);
        document.setTipo(DocumentoCommerciale.Tipo.ACQUISTO);
        document.setNumero(1);
        document.setAnno(2026);
        document.setData(LocalDate.of(2026, 10, 5));
        document.setValidoFinoAl(LocalDate.of(2026, 11, 4));
        document.setOggetto("Intervento <urgente>");
        document.setControparte("<script>fornitore</script>");
        document.setRiferimento("Ordine <img>");
        document.getRighe().add(new RigaDocumentoCommerciale(1, 1, "Prodotto <img>",
                BigDecimal.ONE, new BigDecimal("12.00"), BigDecimal.ZERO, new BigDecimal("22")));

        String html = DocumentoCommercialeHtml.of(document,
                DocumentAppearance.defaults(), CompanyProfile.sample());

        assertTrue(html.contains("&lt;script&gt;"));
        assertTrue(html.contains("Ordine &lt;img&gt;"));
        assertTrue(html.contains("Valido fino al:"));
        assertTrue(html.contains("2026-11-04"));
        assertTrue(html.contains("Oggetto:</strong> Intervento &lt;urgente&gt;"));
        assertTrue(html.contains("Prodotto &lt;img&gt;"));
        assertFalse(html.contains("<script>"));
        assertFalse(html.contains("<img>"));
    }
}
