package com.pmi.fatture.ui;

import com.pmi.fatture.model.VersamentoIva;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;

final class VersamentoIvaDialog extends JDialog {
    private final JComboBox<VersamentoIva.TipoPeriodo> tipoPeriodo =
            new JComboBox<>(VersamentoIva.TipoPeriodo.values());
    private final JTextField anno = new JTextField(Integer.toString(LocalDate.now().getYear()), 10);
    private final JComboBox<Integer> periodo = new JComboBox<>();
    private final JTextField data = new JTextField(LocalDate.now().toString(), 12);
    private final JTextField importo = new JTextField(12);
    private final JTextField riferimento = new JTextField(24);
    private final JTextField note = new JTextField(24);
    private VersamentoIva result;

    VersamentoIvaDialog(Window owner, VersamentoIva existing) {
        super(owner, existing == null ? "Registra versamento IVA" : "Modifica versamento IVA",
                ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        tipoPeriodo.addActionListener(event -> aggiornaPeriodi());
        if (existing != null) {
            tipoPeriodo.setSelectedItem(existing.tipoPeriodo());
            anno.setText(Integer.toString(existing.anno()));
            data.setText(existing.dataVersamento().toString());
            importo.setText(existing.importo().toPlainString());
            riferimento.setText(existing.riferimento());
            note.setText(existing.note());
        }
        aggiornaPeriodi();
        if (existing != null) periodo.setSelectedItem(existing.periodo());

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, form, 0, "Periodicità", tipoPeriodo);
        Ui.rigaForm(gbc, form, 1, "Anno", anno);
        Ui.rigaForm(gbc, form, 2, "Periodo", periodo);
        Ui.rigaForm(gbc, form, 3, "Data versamento (aaaa-mm-gg)", data);
        Ui.rigaForm(gbc, form, 4, "Importo versato (€)", importo);
        Ui.rigaForm(gbc, form, 5, "Riferimento (F24, protocollo)", riferimento);
        Ui.rigaForm(gbc, form, 6, "Note", note);

        JButton save = new JButton("Salva");
        JButton cancel = new JButton("Annulla");
        Ui.stylePrimary(save);
        Ui.styleSecondary(cancel);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(cancel);
        actions.add(save);
        cancel.addActionListener(event -> dispose());
        save.addActionListener(event -> salva(existing));
        add(form, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(save);
        pack();
        setLocationRelativeTo(owner);
    }

    private void aggiornaPeriodi() {
        periodo.removeAllItems();
        VersamentoIva.TipoPeriodo selected = (VersamentoIva.TipoPeriodo) tipoPeriodo.getSelectedItem();
        if (selected == null) return;
        for (int index = 1; index <= selected.numeroPeriodi(); index++) periodo.addItem(index);
    }

    private void salva(VersamentoIva existing) {
        try {
            VersamentoIva.TipoPeriodo type = (VersamentoIva.TipoPeriodo) tipoPeriodo.getSelectedItem();
            int year = Integer.parseInt(anno.getText().trim());
            int period = (Integer) periodo.getSelectedItem();
            LocalDate paymentDate = LocalDate.parse(data.getText().trim());
            BigDecimal amount = Ui.bd(importo.getText());
            result = new VersamentoIva(existing == null ? 0 : existing.id(), type, year, period,
                    paymentDate, amount, riferimento.getText().trim(), note.getText().trim());
            dispose();
        } catch (RuntimeException ex) {
            Ui.error(this, "Dati del versamento non validi: " + ex.getMessage());
        }
    }

    VersamentoIva risultato() {
        return result;
    }
}
