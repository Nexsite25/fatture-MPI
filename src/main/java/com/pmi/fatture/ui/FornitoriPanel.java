package com.pmi.fatture.ui;

import com.pmi.fatture.config.AppRole;
import com.pmi.fatture.model.Fornitore;
import com.pmi.fatture.service.FornitoreService;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public class FornitoriPanel extends CrudPanel<Fornitore> {
    public FornitoriPanel() {
        super("Fornitori", new String[]{"Ragione sociale", "P.IVA", "Città", "Telefono", "Email"});
    }

    @Override protected List<Fornitore> load() { return FornitoreService.findAll(); }
    @Override protected Object[] row(Fornitore f) {
        return new Object[]{f.ragioneSociale(), f.piva(), f.citta(), f.telefono(), f.email()};
    }
    @Override protected void onAdd() { modifica(null); }
    @Override protected void onEdit(Fornitore f) { modifica(f); }

    private void modifica(Fornitore esistente) {
        FornitoreDialog dialog = new FornitoreDialog(SwingUtilities.getWindowAncestor(this), esistente);
        dialog.setVisible(true);
        if (dialog.risultato() == null) return;
        try {
            FornitoreService.salva(dialog.risultato());
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    @Override protected void onDelete(Fornitore f) {
        if (!AppRole.current().canDeleteMasters()) {
            Ui.error(this, "Eliminazione fornitori riservata al ruolo ADMIN.");
            return;
        }
        if (!Ui.conferma(this, "Eliminare il fornitore \"" + f.ragioneSociale() + "\"?")) return;
        try {
            FornitoreService.elimina(f.id());
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }
}

final class FornitoreDialog extends JDialog {
    private final JTextField[] fields = new JTextField[9];
    private final String[] labels = {"Ragione sociale *", "Partita IVA", "Codice fiscale", "Indirizzo",
            "CAP", "Città", "Provincia", "Email", "Telefono"};
    private final Fornitore base;
    private Fornitore result;

    FornitoreDialog(Window owner, Fornitore base) {
        super(owner, base == null ? "Nuovo fornitore" : "Modifica fornitore", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        this.base = base;
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        String[] valori = base == null ? new String[9] : new String[]{base.ragioneSociale(), base.piva(),
                base.cf(), base.indirizzo(), base.cap(), base.citta(), base.provincia(), base.email(), base.telefono()};
        for (int i = 0; i < fields.length; i++) {
            fields[i] = new JTextField(24);
            fields[i].setText(valori[i] == null ? "" : valori[i]);
            Ui.rigaForm(gbc, form, i, labels[i], fields[i]);
        }
        JButton save = new JButton("Salva");
        Ui.stylePrimary(save);
        JButton cancel = new JButton("Annulla");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(cancel);
        actions.add(save);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> salva());
        add(new JScrollPane(form), BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(save);
    }

    private void salva() {
        int[] max = {150, 20, 20, 150, 10, 100, 50, 120, 30};
        for (int i = 0; i < fields.length; i++) {
            if (fields[i].getText().trim().length() > max[i]) {
                Ui.error(this, labels[i] + " supera il limite di " + max[i] + " caratteri.");
                fields[i].requestFocusInWindow();
                return;
            }
        }
        if (fields[0].getText().isBlank()) {
            Ui.error(this, "La ragione sociale è obbligatoria.");
            return;
        }
        result = new Fornitore(base == null ? 0 : base.id(), value(0), value(1), value(2),
                value(3), value(4), value(5), value(6), value(7), value(8));
        dispose();
    }

    private String value(int index) { return fields[index].getText().trim(); }
    Fornitore risultato() { return result; }
}
