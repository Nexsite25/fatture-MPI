package com.pmi.fatture.ui;

import com.pmi.fatture.config.AppRole;
import com.pmi.fatture.model.Prodotto;
import com.pmi.fatture.service.ProdottoService;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public class ProdottiPanel extends CrudPanel<Prodotto> {

    public ProdottiPanel() {
        super("Prodotti e servizi", new String[]{"Codice", "Descrizione", "Prezzo", "U.M.", "Attivo"});
    }

    @Override
    protected List<Prodotto> load() {
        return ProdottoService.findAll();
    }

    @Override
    protected Object[] row(Prodotto p) {
        return new Object[]{p.codice(), p.descrizione(), Ui.eur(p.prezzo()), p.unitaMisura(),
                p.attivo() ? "Sì" : "No"};
    }

    @Override
    protected void onAdd() {
        ProdottoDialog d = new ProdottoDialog(SwingUtilities.getWindowAncestor(this), null);
        d.setVisible(true);
        if (d.getResult() != null) {
            try {
                ProdottoService.salva(d.getResult());
                refresh();
            } catch (RuntimeException ex) {
                Ui.error(this, ex.getMessage());
            }
        }
    }

    @Override
    protected void onEdit(Prodotto p) {
        ProdottoDialog d = new ProdottoDialog(SwingUtilities.getWindowAncestor(this), p);
        d.setVisible(true);
        if (d.getResult() != null) {
            try {
                ProdottoService.salva(d.getResult());
                refresh();
            } catch (RuntimeException ex) {
                Ui.error(this, ex.getMessage());
            }
        }
    }

    @Override
    protected void onDelete(Prodotto p) {
        if (!AppRole.current().canDeleteMasters()) {
            Ui.error(this, "Eliminazione prodotti riservata al ruolo ADMIN.");
            return;
        }
        if (Ui.conferma(this, "Eliminare \"" + p.descrizione() + "\" dal listino?")) {
            try {
                ProdottoService.elimina(p.id());
                refresh();
            } catch (RuntimeException ex) {
                Ui.error(this, ex.getMessage());
            }
        }
    }
}

class ProdottoDialog extends JDialog {

    private final JTextField txtCodice = new JTextField(20);
    private final JTextField txtDescrizione = new JTextField(28);
    private final JTextField txtPrezzo = new JTextField("0,00", 10);
    private final JTextField txtUnita = new JTextField("pz", 6);
    private final JCheckBox chkAttivo = new JCheckBox("Attivo", true);
    private Prodotto result;

    ProdottoDialog(Window owner, Prodotto esistente) {
        super(owner, esistente == null ? "Nuovo prodotto/servizio" : "Modifica prodotto/servizio",
                ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, form, 0, "Codice", txtCodice);
        Ui.rigaForm(gbc, form, 1, "Descrizione *", txtDescrizione);
        Ui.rigaForm(gbc, form, 2, "Prezzo (€)", txtPrezzo);
        Ui.rigaForm(gbc, form, 3, "Unità di misura", txtUnita);
        Ui.rigaForm(gbc, form, 4, "", chkAttivo);

        if (esistente != null) {
            txtCodice.setText(esistente.codice());
            txtDescrizione.setText(esistente.descrizione());
            txtPrezzo.setText(esistente.prezzo().toPlainString().replace(".", ","));
            txtUnita.setText(esistente.unitaMisura());
            chkAttivo.setSelected(esistente.attivo());
        }

        JButton btnSalva = new JButton("Salva");
        Ui.stylePrimary(btnSalva);
        JButton btnAnnulla = new JButton("Annulla");
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(btnAnnulla);
        pulsanti.add(btnSalva);

        btnAnnulla.addActionListener(e -> dispose());
        btnSalva.addActionListener(e -> {
            if (txtDescrizione.getText().isBlank()) {
                Ui.error(this, "La descrizione è obbligatoria.");
                return;
            }
            try {
                result = new Prodotto(esistente == null ? 0 : esistente.id(),
                        txtCodice.getText().trim(), txtDescrizione.getText().trim(),
                        Ui.bd(txtPrezzo.getText()), txtUnita.getText().trim(), chkAttivo.isSelected());
            } catch (NumberFormatException ex) {
                Ui.error(this, "Prezzo non valido.");
                return;
            }
            dispose();
        });

        getContentPane().add(form, BorderLayout.CENTER);
        getContentPane().add(pulsanti, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(btnSalva);
    }

    Prodotto getResult() {
        return result;
    }
}
