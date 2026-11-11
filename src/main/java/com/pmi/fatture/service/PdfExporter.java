package com.pmi.fatture.service;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.pmi.fatture.model.Fattura;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public class PdfExporter {

    public static byte[] genera(Fattura f) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            render(f, output);
            return output.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Errore durante la generazione del PDF: " + e.getMessage(), e);
        }
    }

    public static void esporta(Fattura f, Path destinazione) {
        try (OutputStream os = Files.newOutputStream(destinazione)) {
            render(f, os);
        } catch (Exception e) {
            throw new RuntimeException("Errore durante l'esportazione PDF: " + e.getMessage(), e);
        }
    }

    private static void render(Fattura f, OutputStream output) throws Exception {
        PdfRendererBuilder builder = new PdfRendererBuilder();
        builder.useFastMode();
        builder.withHtmlContent(InvoiceHtml.of(f), null);
        builder.toStream(output);
        builder.run();
    }
}
