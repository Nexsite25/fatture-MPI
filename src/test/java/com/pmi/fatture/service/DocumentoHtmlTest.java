package com.pmi.fatture.service;

import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.RigaDocumentoTrasporto;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentoHtmlTest {
    @Test
    void escapesCounterpartyAndLineContent() {
        DocumentoTrasporto ddt = new DocumentoTrasporto();
        ddt.setTipo(DocumentoTrasporto.Tipo.ACQUISTO);
        ddt.setSerie("A");
        ddt.setNumero(1);
        ddt.setAnno(2026);
        ddt.setData(LocalDate.of(2026, 10, 5));
        ddt.setControparte("<script>alert('x')</script>");
        ddt.setDestinazioneMerce("<script>destinazione</script>");
        ddt.getRighe().add(new RigaDocumentoTrasporto(1, 1, "Prodotto <img>",
                BigDecimal.ONE, new BigDecimal("12.00"), BigDecimal.ZERO, new BigDecimal("22")));

        String html = DocumentoHtml.of(ddt, DocumentAppearance.defaults(), CompanyProfile.sample());

        assertTrue(html.contains("&lt;script&gt;"));
        assertTrue(html.contains("Prodotto &lt;img&gt;"));
        assertTrue(html.contains("Destinazione merce:"));
        assertTrue(html.contains("&lt;script&gt;destinazione&lt;/script&gt;"));
        assertFalse(html.contains("<script>"));
        assertFalse(html.contains("<img>"));
    }

    @Test
    void printsVatNatureOnNonTaxableRows() {
        DocumentoTrasporto ddt = new DocumentoTrasporto();
        ddt.setTipo(DocumentoTrasporto.Tipo.VENDITA);
        ddt.setSerie("");
        ddt.setNumero(2);
        ddt.setAnno(2026);
        ddt.setData(LocalDate.of(2026, 10, 5));
        ddt.getRighe().add(new RigaDocumentoTrasporto(1, 1, "Operazione esente",
                BigDecimal.ONE, new BigDecimal("100"), BigDecimal.ZERO, BigDecimal.ZERO, "N4"));

        assertTrue(DocumentoHtml.of(ddt, DocumentAppearance.defaults(), CompanyProfile.sample())
                .contains("0% N4"));
    }
}
