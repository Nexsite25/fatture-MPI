package com.pmi.fatture.ui;

import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.RigaDocumentoTrasporto;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

final class NotaCreditoEditorDialog extends JDialog {
    record Result(List<RigaDocumentoTrasporto> righe, String causale, String note) {
    }

    private final List<RigaDocumentoTrasporto> rows = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Descrizione", "Quantità da stornare", "Imponibile", "IVA", "Totale"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JTextField causale = new JTextField("Reso / rettifica", 28);
    private final JTextField note = new JTextField(28);
    private final BigDecimal residuoFattura;
    private final JLabel totalLabel = new JLabel();
    private Result result;

    NotaCreditoEditorDialog(Window owner, DocumentoTrasporto ddt, BigDecimal residuoFattura) {
        super(owner, "Crea nota di credito", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        this.residuoFattura = residuoFattura;
        rows.addAll(ddt.getRighe());
        note.setText("Riferimento DDT " + ddt.numeroFormattato());
        aggiornaRighe();
        Ui.styleTable(table);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, form, 0, "Causale *", causale);
        Ui.rigaForm(gbc, form, 1, "Note", note);
        JButton quantity = new JButton("Modifica quantità");
        JButton remove = new JButton("Escludi riga");
        JButton save = new JButton("Genera nota");
        JButton cancel = new JButton("Annulla");
        Ui.styleSecondary(quantity);
        Ui.styleSecondary(remove);
        Ui.stylePrimary(save);
        JPanel rowActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        rowActions.add(quantity);
        rowActions.add(remove);
        quantity.addActionListener(e -> modificaQuantita());
        remove.addActionListener(e -> {
            int selected = table.getSelectedRow();
            if (selected >= 0) {
                rows.remove(selected);
                aggiornaRighe();
            }
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(cancel);
        actions.add(save);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> conferma());

        JPanel list = new JPanel(new BorderLayout(0, 5));
        list.setBorder(BorderFactory.createTitledBorder("Righe da stornare (quantità iniziali dal DDT)"));
        list.add(rowActions, BorderLayout.NORTH);
        JScrollPane tableScroll = new JScrollPane(table);
        Ui.styleScroll(tableScroll);
        list.add(tableScroll, BorderLayout.CENTER);
        JPanel listBottom = new JPanel(new BorderLayout());
        listBottom.add(new JLabel("Residuo fattura: " + Ui.eur(residuoFattura)), BorderLayout.WEST);
        listBottom.add(totalLabel, BorderLayout.EAST);
        list.add(listBottom, BorderLayout.SOUTH);
        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.add(form, BorderLayout.NORTH);
        center.add(list, BorderLayout.CENTER);
        center.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));
        add(center, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        setSize(760, 550);
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(save);
    }

    private void modificaQuantita() {
        int selected = table.getSelectedRow();
        if (selected < 0) {
            Ui.info(this, "Selezionare una riga.");
            return;
        }
        RigaDocumentoTrasporto row = rows.get(selected);
        String value = JOptionPane.showInputDialog(this,
                "Quantità da stornare (massimo " + row.quantita() + "):",
                row.quantita().toPlainString());
        if (value == null) return;
        try {
            BigDecimal quantity = new BigDecimal(value.trim().replace(',', '.'));
            if (quantity.signum() <= 0 || quantity.compareTo(row.quantita()) > 0) {
                throw new IllegalArgumentException("La quantità deve essere maggiore di zero e non superare il DDT.");
            }
            rows.set(selected, new RigaDocumentoTrasporto(row.id(), row.documentoId(), row.descrizione(),
                    quantity, row.prezzoUnitario(), row.scontoPercentuale(), row.aliquotaIva(), row.naturaIva()));
            aggiornaRighe();
            table.setRowSelectionInterval(selected, selected);
        } catch (RuntimeException ex) {
            Ui.error(this, "Quantità non valida: " + ex.getMessage());
        }
    }

    private void aggiornaRighe() {
        model.setRowCount(0);
        BigDecimal total = BigDecimal.ZERO;
        for (RigaDocumentoTrasporto row : rows) {
            BigDecimal tax = row.ivaRiga();
            total = total.add(row.imponibileRiga()).add(tax);
            model.addRow(new Object[]{row.descrizione(), row.quantita(),
                    Ui.eur(row.imponibileRiga()), Ui.eur(tax), Ui.eur(row.imponibileRiga().add(tax))});
        }
        totalLabel.setText("Totale nota stimato: " + Ui.eur(total));
    }

    private void conferma() {
        if (causale.getText().isBlank() || causale.getText().trim().length() > 120) {
            Ui.error(this, "Inserire una causale entro 120 caratteri.");
            return;
        }
        if (note.getText().trim().length() > 500) {
            Ui.error(this, "Le note possono contenere al massimo 500 caratteri.");
            return;
        }
        if (rows.isEmpty()) {
            Ui.error(this, "Selezionare almeno una riga da stornare.");
            return;
        }
        BigDecimal total = rows.stream().map(row -> row.imponibileRiga().add(row.ivaRiga()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(residuoFattura) > 0) {
            Ui.error(this, "Il totale della nota supera il residuo della fattura collegata.");
            return;
        }
        result = new Result(List.copyOf(rows), causale.getText().trim(), note.getText().trim());
        dispose();
    }

    Result risultato() { return result; }
}
