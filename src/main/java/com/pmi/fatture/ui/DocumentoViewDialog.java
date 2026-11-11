package com.pmi.fatture.ui;

import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.NotaCredito;
import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.service.DocumentoHtml;
import com.pmi.fatture.service.DocumentoCommercialeHtml;
import com.pmi.fatture.service.ExcelExporter;
import com.pmi.fatture.service.HtmlPdfExporter;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;

final class DocumentoViewDialog extends JDialog {
    DocumentoViewDialog(Window owner, DocumentoTrasporto d) {
        this(owner, "DDT " + d.numeroFormattato(), DocumentoHtml.of(d), null);
    }

    DocumentoViewDialog(Window owner, NotaCredito nota) {
        this(owner, "Nota di credito " + nota.numeroFormattato(), DocumentoHtml.of(nota), null);
    }

    DocumentoViewDialog(Window owner, DocumentoCommerciale doc) {
        this(owner, doc.getCategoria().name() + " " + doc.numeroFormattato(),
                DocumentoCommercialeHtml.of(doc), doc);
    }

    DocumentoViewDialog(Window owner, DocumentoCommerciale doc, String html) {
        this(owner, doc.getCategoria().name() + " " + doc.numeroFormattato(), html, doc);
    }

    private DocumentoViewDialog(Window owner, String titolo, String html, DocumentoCommerciale documentoCommerciale) {
        super(owner, titolo, ModalityType.MODELESS);
        Ui.styleDialog(this);
        JEditorPane preview = new JEditorPane("text/html", html);
        preview.setEditable(false);
        preview.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        preview.setCaretPosition(0);
        JButton print = new JButton("Stampa");
        JButton pdf = new JButton("Esporta PDF");
        JButton excel = new JButton("Esporta Excel");
        JButton close = new JButton("Chiudi");
        Ui.styleSecondary(print);
        Ui.stylePrimary(pdf);
        Ui.styleSecondary(excel);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(close);
        actions.add(print);
        actions.add(pdf);
        if (documentoCommerciale != null) actions.add(excel);
        close.addActionListener(e -> dispose());
        print.addActionListener(e -> {
            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            AppExecutors.virtualExecutor().submit(() -> {
                try {
                    preview.print();
                    SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor()));
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> {
                        setCursor(Cursor.getDefaultCursor());
                        Ui.error(this, "Errore durante la stampa: " + ex.getMessage());
                    });
                }
            });
        });
        pdf.addActionListener(e -> esporta(html, titolo));
        if (documentoCommerciale != null) {
            excel.addActionListener(e -> esportaExcel(documentoCommerciale));
        }
        add(new JScrollPane(preview), BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        setSize(780, 820);
        setLocationRelativeTo(owner);
    }

    private void esportaExcel(DocumentoCommerciale documento) {
        String nome = documento.getCategoria().name() + "-"
                + documento.numeroFormattato().replace('/', '-');
        var percorso = SpreadsheetExportDialog.scegliPercorso(this, nome);
        if (percorso.isEmpty()) return;
        Path destination = percorso.get();
        runExport(() -> ExcelExporter.esporta(documento, destination),
                "File Excel esportato in:\n" + destination.toAbsolutePath());
    }

    private void esporta(String html, String titolo) {
        JFileChooser chooser = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
        chooser.setSelectedFile(new java.io.File(titolo.replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path destination = chooser.getSelectedFile().toPath();
        runExport(() -> HtmlPdfExporter.esporta(html, destination),
                "PDF esportato in:\n" + destination.toAbsolutePath());
    }

    private void runExport(Runnable export, String successMessage) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                export.run();
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    Ui.info(this, successMessage);
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    Ui.error(this, ex.getMessage() == null
                            ? "Esportazione non riuscita." : ex.getMessage());
                });
            }
        });
    }
}
