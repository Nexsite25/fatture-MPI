package com.pmi.fatture.service;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class HtmlPdfExporter {
    private HtmlPdfExporter() {
    }

    public static void esporta(String html, Path destinazione) {
        try (OutputStream output = Files.newOutputStream(destinazione)) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withHtmlContent(html, null);
            builder.toStream(output);
            builder.run();
        } catch (Exception e) {
            throw new RuntimeException("Errore esportazione PDF: " + e.getMessage(), e);
        }
    }
}
