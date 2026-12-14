package com.pmi.fatture.ui;

import com.pmi.fatture.config.AppRole;
import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.service.ClienteService;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public class ClientiPanel extends CrudPanel<Cliente> {

    public ClientiPanel() {
        super("Clienti", new String[]{"Ragione sociale", "P.IVA", "Città", "Telefono", "Email"});
    }

    @Override
    protected List<Cliente> load() {
        return ClienteService.findAll();
    }

    @Override
    protected Object[] row(Cliente c) {
        return new Object[]{c.ragioneSociale(), c.piva(), c.citta(), c.telefono(), c.email()};
    }

    @Override
    protected void onAdd() {
        ClienteDialog d = new ClienteDialog(SwingUtilities.getWindowAncestor(this), null);
        d.setVisible(true);
        if (d.getResult() != null) {
            salvaCliente(d.getResult());
        }
    }

    @Override
    protected void onEdit(Cliente c) {
        ClienteDialog d = new ClienteDialog(SwingUtilities.getWindowAncestor(this), c);
        d.setVisible(true);
        if (d.getResult() != null) {
            salvaCliente(d.getResult());
        }
    }

    private void salvaCliente(Cliente cliente) {
        try {
            ClienteService.salva(cliente);
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile salvare il cliente: " + ex.getMessage());
        }
    }

    @Override
    protected void onDelete(Cliente c) {
        if (!AppRole.current().canDeleteMasters()) {
            Ui.error(this, "Solo il ruolo ADMIN può eliminare i clienti.");
            return;
        }
        if (Ui.conferma(this, "Eliminare il cliente \"" + c.ragioneSociale() + "\"?")) {
            try {
                ClienteService.elimina(c.id());
            } catch (RuntimeException ex) {
                Ui.error(this, ex.getMessage());
            }
            refresh();
        }
    }
}

class ClienteDialog extends JDialog {

    private final JTextField txtRagione = new JTextField(24);
    private final JTextField txtPiva = new JTextField(24);
    private final JTextField txtCf = new JTextField(24);
    private final JTextField txtIndirizzo = new JTextField(24);
    private final JTextField txtCap = new JTextField(24);
    private final JTextField txtCitta = new JTextField(24);
    private final JTextField txtProvincia = new JTextField(24);
    private final JTextField txtNazione = new JTextField(24);
    private final JTextField txtEmail = new JTextField(24);
    private final JTextField txtTelefono = new JTextField(24);
    private final JTextField txtPec = new JTextField(24);
    private final JTextField txtCodiceDestinatario = new JTextField(24);
    private Cliente result;

    ClienteDialog(Window owner, Cliente esistente) {
        super(owner, esistente == null ? "Nuovo cliente" : "Modifica cliente", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, form, 0, "Ragione sociale *", txtRagione);
        Ui.rigaForm(gbc, form, 1, "Partita IVA", txtPiva);
        Ui.rigaForm(gbc, form, 2, "Codice fiscale", txtCf);
        Ui.rigaForm(gbc, form, 3, "Indirizzo", txtIndirizzo);
        Ui.rigaForm(gbc, form, 4, "CAP", txtCap);
        Ui.rigaForm(gbc, form, 5, "Città", txtCitta);
        Ui.rigaForm(gbc, form, 6, "Provincia", txtProvincia);
        Ui.rigaForm(gbc, form, 7, "Nazione (ISO)", txtNazione);
        Ui.rigaForm(gbc, form, 8, "Email", txtEmail);
        Ui.rigaForm(gbc, form, 9, "Telefono", txtTelefono);
        Ui.rigaForm(gbc, form, 10, "PEC", txtPec);
        Ui.rigaForm(gbc, form, 11, "Codice destinatario SDI", txtCodiceDestinatario);

        if (esistente != null) {
            txtRagione.setText(esistente.ragioneSociale());
            txtPiva.setText(esistente.piva());
            txtCf.setText(esistente.cf());
            txtIndirizzo.setText(esistente.indirizzo());
            txtCap.setText(esistente.cap());
            txtCitta.setText(esistente.citta());
            txtProvincia.setText(esistente.provincia());
            txtNazione.setText(esistente.nazione());
            txtEmail.setText(esistente.email());
            txtTelefono.setText(esistente.telefono());
            txtPec.setText(esistente.pec());
            txtCodiceDestinatario.setText(esistente.codiceDestinatario());
        } else {
            txtNazione.setText("IT");
        }

        JButton btnSalva = new JButton("Salva");
        Ui.stylePrimary(btnSalva);
        JButton btnAnnulla = new JButton("Annulla");
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(btnAnnulla);
        pulsanti.add(btnSalva);

        btnAnnulla.addActionListener(e -> dispose());
        btnSalva.addActionListener(e -> {
            if (txtRagione.getText().isBlank()) {
                Ui.error(this, "La ragione sociale è obbligatoria.");
                return;
            }
            String codice = txtCodiceDestinatario.getText().trim().toUpperCase();
            if (!codice.isEmpty() && codice.length() != 7) {
                Ui.error(this, "Il codice destinatario SDI deve avere 7 caratteri (es. 0000000 o XXXXXXX).");
                txtCodiceDestinatario.requestFocusInWindow();
                return;
            }
            if ("XXXXXXX".equals(codice) && txtPec.getText().trim().isBlank()) {
                Ui.error(this, "Per la Pubblica Amministrazione (XXXXXXX) è consigliata la PEC del destinatario.");
            }
            if (!validaLunghezza("Ragione sociale", txtRagione, 150)
                    || !validaLunghezza("Partita IVA", txtPiva, 20)
                    || !validaLunghezza("Codice fiscale", txtCf, 20)
                    || !validaLunghezza("Indirizzo", txtIndirizzo, 150)
                    || !validaLunghezza("CAP", txtCap, 10)
                    || !validaLunghezza("Città", txtCitta, 100)
                    || !validaLunghezza("Provincia", txtProvincia, 50)
                    || !validaLunghezza("Nazione", txtNazione, 2)
                    || !validaLunghezza("Email", txtEmail, 120)
                    || !validaLunghezza("Telefono", txtTelefono, 30)
                    || !validaLunghezza("PEC", txtPec, 120)
                    || !validaLunghezza("Codice destinatario", txtCodiceDestinatario, 7)) {
                return;
            }
            result = new Cliente(esistente == null ? 0 : esistente.id(),
                    txtRagione.getText().trim(), txtPiva.getText().trim(), txtCf.getText().trim(),
                    txtIndirizzo.getText().trim(), txtCap.getText().trim(), txtCitta.getText().trim(),
                    txtProvincia.getText().trim(), txtEmail.getText().trim(), txtTelefono.getText().trim(),
                    txtPec.getText().trim(), codice,
                    txtNazione.getText().trim().isBlank() ? "IT" : txtNazione.getText().trim());
            dispose();
        });

        getContentPane().add(new JScrollPane(form), BorderLayout.CENTER);
        getContentPane().add(pulsanti, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(btnSalva);
    }

    private boolean validaLunghezza(String etichetta, JTextField campo, int massimo) {
        if (campo.getText().trim().length() <= massimo) return true;
        Ui.error(this, etichetta + " può contenere al massimo " + massimo + " caratteri.");
        campo.requestFocusInWindow();
        return false;
    }

    Cliente getResult() {
        return result;
    }
}
