package com.pmi.fatture.ui;

import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.service.ExcelExporter;
import com.pmi.fatture.service.InvoiceHtml;
import com.pmi.fatture.service.PdfExporter;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;

/** Anteprima della fattura con stampa ed esportazione PDF. */
public class FatturaViewDialog extends JDialog {

    public FatturaViewDialog(Window owner, Fattura f) {
        this(owner, f, InvoiceHtml.of(f));
    }

    FatturaViewDialog(Window owner, Fattura f, String html) {
        super(owner, "Fattura " + f.numeroFormattato(), ModalityType.MODELESS);
        Ui.styleDialog(this);

        JEditorPane pane = new JEditorPane("text/html", html);
        pane.setEditable(false);
        pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        pane.setCaretPosition(0);

        JButton bStampa = new JButton("Stampa", Ui.icon(Ui.IconName.PRINT, Ui.TEXT, 15));
        JButton bPdf = new JButton("Esporta PDF", Ui.icon(Ui.IconName.PDF, Color.WHITE, 15));
        JButton bExcel = new JButton("Esporta Excel");
        Ui.styleSecondary(bStampa);
        Ui.stylePrimary(bPdf);
        Ui.styleSecondary(bExcel);
        JButton bChiudi = new JButton("Chiudi");
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(bStampa);
        pulsanti.add(bPdf);
        pulsanti.add(bExcel);
        pulsanti.add(bChiudi);

        bChiudi.addActionListener(e -> dispose());
        bStampa.addActionListener(e -> {
            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
            AppExecutors.virtualExecutor().submit(() -> {
                try {
                    pane.print();
                    SwingUtilities.invokeLater(() -> setCursor(Cursor.getDefaultCursor()));
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> {
                        setCursor(Cursor.getDefaultCursor());
                        Ui.error(this, "Errore durante la stampa: " + ex.getMessage());
                    });
                }
            });
        });
        bPdf.addActionListener(e -> esportaPdf(f));
        bExcel.addActionListener(e -> esportaExcel(f));

        getContentPane().add(new JScrollPane(pane), BorderLayout.CENTER);
        getContentPane().add(pulsanti, BorderLayout.SOUTH);
        setSize(720, 820);
        setLocationRelativeTo(owner);
    }

    private void esportaExcel(Fattura fattura) {
        var percorso = SpreadsheetExportDialog.scegliPercorso(this, fattura.numeroFormattato());
        if (percorso.isEmpty()) return;
        Path destination = percorso.get();
        runExport(() -> ExcelExporter.esporta(fattura, destination),
                "File Excel esportato in:\n" + destination.toAbsolutePath());
    }

    private void esportaPdf(Fattura fattura) {
        JFileChooser chooser = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
        chooser.setSelectedFile(new java.io.File(fattura.numeroFormattato() + ".pdf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path destination = chooser.getSelectedFile().toPath();
        runExport(() -> PdfExporter.esporta(fattura, destination),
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
