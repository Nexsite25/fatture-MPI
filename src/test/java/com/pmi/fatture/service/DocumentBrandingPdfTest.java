package com.pmi.fatture.service;

import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.RigaDocumentoTrasporto;
import com.pmi.fatture.model.RigaFattura;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentBrandingPdfTest {
    @TempDir
    Path directory;

    @Test
    void exportsInvoiceWithConfiguredBrandingAndLayout() throws Exception {
        Fattura invoice = new Fattura();
        invoice.setAnno(2026);
        invoice.setNumero(3);
        invoice.setData(LocalDate.of(2026, 10, 19));
        invoice.setClienteDenominazione("Cliente Demo");
        invoice.getRighe().add(new RigaFattura(0, 0, "Consulenza",
                BigDecimal.ONE, new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("22")));
        DocumentAppearance defaults = DocumentAppearance.defaults();
        var elements = defaults.elements().stream()
                .map(element -> element.id().equals("title")
                        ? element.moveResize(20, 45, 170, 20) : element)
                .toList();
        Path logo = directory.resolve("logo.png");
        Path signature = directory.resolve("signature.png");
        BufferedImage image = new BufferedImage(20, 10, BufferedImage.TYPE_INT_RGB);
        ImageIO.write(image, "png", logo.toFile());
        ImageIO.write(image, "png", signature.toFile());
        DocumentAppearance appearance = new DocumentAppearance(
                "Lato", "#123456", "#654321", 12, elements, logo.toString(), signature.toString());
        Path pdf = directory.resolve("invoice.pdf");

        HtmlPdfExporter.esporta(InvoiceHtml.of(invoice, appearance,
                new CompanyProfile("PMI Demo", "", "", "", "", "", "", "", "", "", "", "RF01", "IT")), pdf);

        try (PDDocument document = PDDocument.load(pdf.toFile())) {
            String text = new PDFTextStripper().getText(document);
            boolean logoRendered = false;
            for (var name : document.getPage(0).getResources().getXObjectNames()) {
                if (document.getPage(0).getResources().getXObject(name) instanceof PDImageXObject) {
                    logoRendered = true;
                    break;
                }
            }
            assertTrue(text.contains("PMI Demo"));
            assertTrue(text.contains("Cliente Demo"));
            assertTrue(text.contains("Consulenza"));
            assertTrue(text.contains("TOTALE DA PAGARE"));
            assertTrue(logoRendered, "Il logo configurato deve essere presente nel PDF generato.");
        }
    }

    @Test
    void exportsDeliveryNoteUsingTheSharedLayout() throws Exception {
        DocumentoTrasporto deliveryNote = new DocumentoTrasporto();
        deliveryNote.setSerie("A");
        deliveryNote.setNumero(7);
        deliveryNote.setAnno(2026);
        deliveryNote.setData(LocalDate.of(2026, 10, 19));
        deliveryNote.setControparte("Cliente DDT");
        deliveryNote.setCausale("Vendita");
        deliveryNote.getRighe().add(new RigaDocumentoTrasporto(0, 0, "Merce",
                BigDecimal.ONE, new BigDecimal("20"), BigDecimal.ZERO, new BigDecimal("22")));
        Path pdf = directory.resolve("ddt.pdf");

        HtmlPdfExporter.esporta(DocumentoHtml.of(deliveryNote,
                DocumentAppearance.defaults(), CompanyProfile.sample()), pdf);

        try (PDDocument document = PDDocument.load(pdf.toFile())) {
            String text = new PDFTextStripper().getText(document);
            assertTrue(text.contains("DDT DI VENDITA"));
            assertTrue(text.contains("Cliente DDT"));
            assertTrue(text.contains("Merce"));
            assertTrue(text.contains("Azienda Demo"));
        }
    }
}
