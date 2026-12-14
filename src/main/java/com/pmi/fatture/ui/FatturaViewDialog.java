package com.pmi.fatture.ui;

import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.service.ExcelExporter;
import com.pmi.fatture.service.InvoiceHtml;
import com.pmi.fatture.service.PdfExporter;

import javax.swing.*;
import java.awt.*;
import java.awt.print.PrinterException;
import java.nio.file.Path;
import java.util.List;

/** Anteprima della fattura con stampa, esportazione PDF e convalida FE. */
public class FatturaViewDialog extends JDialog {

    public FatturaViewDialog(Window owner, Fattura f) {
        this(owner, f, List.of());
    }

    public FatturaViewDialog(Window owner, Fattura f, List<String> validationErrors) {
        super(owner, "Anteprima " + f.numeroFormattato(), ModalityType.MODELESS);
        Ui.styleDialog(this);

        JEditorPane pane = new JEditorPane("text/html", InvoiceHtml.of(f));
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
            try {
                pane.print();
            } catch (PrinterException ex) {
                Ui.error(this, "Errore durante la stampa: " + ex.getMessage());
            }
        });
        bPdf.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
            fc.setSelectedFile(new java.io.File(f.numeroFormattato() + ".pdf"));
            if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
            try {
                PdfExporter.esporta(f, fc.getSelectedFile().toPath());
                Ui.info(this, "PDF esportato in:\n" + fc.getSelectedFile().getAbsolutePath());
            } catch (RuntimeException ex) {
                Ui.error(this, ex.getMessage());
            }
        });
        bExcel.addActionListener(e -> esportaExcel(f));

        getContentPane().setLayout(new BorderLayout());
        if (validationErrors != null && !validationErrors.isEmpty()) {
            DefaultListModel<String> model = new DefaultListModel<>();
            validationErrors.forEach(model::addElement);
            JList<String> listaErrori = new JList<>(model);
            listaErrori.setVisibleRowCount(Math.min(6, validationErrors.size()));
            JPanel nord = new JPanel(new BorderLayout(0, 4));
            nord.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
            JLabel titolo = new JLabel("Convalida FatturaPA / anagrafica (" + validationErrors.size() + ")");
            titolo.setForeground(new Color(160, 40, 40));
            nord.add(titolo, BorderLayout.NORTH);
            nord.add(new JScrollPane(listaErrori), BorderLayout.CENTER);
            getContentPane().add(nord, BorderLayout.NORTH);
        }
        getContentPane().add(new JScrollPane(pane), BorderLayout.CENTER);
        getContentPane().add(pulsanti, BorderLayout.SOUTH);
        setSize(720, 820);
        setLocationRelativeTo(owner);
    }

    private void esportaExcel(Fattura fattura) {
        var percorso = SpreadsheetExportDialog.scegliPercorso(this, fattura.numeroFormattato());
        if (percorso.isEmpty()) return;
        try {
            ExcelExporter.esporta(fattura, percorso.get());
            Ui.info(this, "File Excel esportato in:\n" + percorso.get().toAbsolutePath());
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }
}
