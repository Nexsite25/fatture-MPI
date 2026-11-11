package com.pmi.fatture.service;

import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.model.RigaDocumentoCommerciale;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentoCommercialePdfTest {
    @TempDir
    Path directory;

    @Test
    void exportsQuotePdfWithTheDocumentDetailsAndTotals() throws Exception {
        DocumentoCommerciale quote = new DocumentoCommerciale();
        quote.setCategoria(DocumentoCommerciale.Categoria.PREVENTIVO);
        quote.setTipo(DocumentoCommerciale.Tipo.VENDITA);
        quote.setNumero(2);
        quote.setAnno(2026);
        quote.setData(LocalDate.of(2026, 10, 15));
        quote.setValidoFinoAl(LocalDate.of(2026, 11, 14));
        quote.setControparte("Cliente Demo");
        quote.getRighe().add(new RigaDocumentoCommerciale(1, 2, "Consulenza", new BigDecimal("2"),
                new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("22")));
        Path pdf = directory.resolve("preventivo.pdf");

        HtmlPdfExporter.esporta(DocumentoCommercialeHtml.of(quote,
                DocumentAppearance.defaults(), CompanyProfile.sample()), pdf);

        try (PDDocument document = PDDocument.load(pdf.toFile())) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("PREVENTIVO"));
            assertTrue(text.contains("Cliente Demo"));
            assertTrue(text.contains("Consulenza"));
            assertTrue(text.contains("Valido fino al"));
            assertTrue(text.contains("2026-11-14"));
            assertTrue(text.contains("24,40"));
        }
    }
}
