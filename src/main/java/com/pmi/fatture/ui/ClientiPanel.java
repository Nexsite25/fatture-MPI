package com.pmi.fatture.ui;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.model.Cliente;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public class ClientiPanel extends CrudPanel<Cliente> {

    public ClientiPanel() {
        super("Clienti", new String[]{"Ragione sociale", "P.IVA", "Città", "Telefono", "Email"});
    }

    @Override
    protected List<Cliente> load() {
        return ClienteDao.findAll();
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
            ClienteDao.salva(cliente);
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile salvare il cliente: " + ex.getMessage());
        }
    }

    @Override
    protected void onDelete(Cliente c) {
        if (Ui.conferma(this, "Eliminare il cliente \"" + c.ragioneSociale() + "\"?")) {
            try {
                ClienteDao.elimina(c.id());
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
    private final JTextField txtEmail = new JTextField(24);
    private final JTextField txtTelefono = new JTextField(24);
    private Cliente result;

    ClienteDialog(Window owner, Cliente esistente) {
        super(owner, esistente == null ? "Nuovo cliente" : "Modifica cliente", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        JPanel form = new JPanel(new GridBagLayout());
        String[] fieldLabels = {"Ragione sociale *", "Partita IVA", "Codice fiscale",
                "Indirizzo", "CAP", "Città", "Provincia", "Email", "Telefono"};
        JComponent[] fields = {txtRagione, txtPiva, txtCf, txtIndirizzo, txtCap,
                txtCitta, txtProvincia, txtEmail, txtTelefono};

        if (esistente != null) {
            txtRagione.setText(esistente.ragioneSociale());
            txtPiva.setText(esistente.piva());
            txtCf.setText(esistente.cf());
            txtIndirizzo.setText(esistente.indirizzo());
            txtCap.setText(esistente.cap());
            txtCitta.setText(esistente.citta());
            txtProvincia.setText(esistente.provincia());
            txtEmail.setText(esistente.email());
            txtTelefono.setText(esistente.telefono());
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
            if (!validaLunghezza("Ragione sociale", txtRagione, 150)
                    || !validaLunghezza("Partita IVA", txtPiva, 20)
                    || !validaLunghezza("Codice fiscale", txtCf, 20)
                    || !validaLunghezza("Indirizzo", txtIndirizzo, 150)
                    || !validaLunghezza("CAP", txtCap, 10)
                    || !validaLunghezza("Città", txtCitta, 100)
                    || !validaLunghezza("Provincia", txtProvincia, 50)
                    || !validaLunghezza("Email", txtEmail, 120)
                    || !validaLunghezza("Telefono", txtTelefono, 30)) {
                return;
            }
            result = new Cliente(esistente == null ? 0 : esistente.id(),
                    txtRagione.getText().trim(), txtPiva.getText().trim(), txtCf.getText().trim(),
                    txtIndirizzo.getText().trim(), txtCap.getText().trim(), txtCitta.getText().trim(),
                    txtProvincia.getText().trim(), txtEmail.getText().trim(), txtTelefono.getText().trim());
            dispose();
        });

        boolean allowTwoColumns = owner != null && owner.getWidth() >= 1200;
        int columns = allowTwoColumns ? 2 : 1;
        int[] activeColumns = {columns};
        Ui.configureResponsiveForm(form, fieldLabels, fields, columns);
        JScrollPane formScroll = new JScrollPane(form);
        formScroll.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        getContentPane().add(formScroll, BorderLayout.CENTER);
        getContentPane().add(pulsanti, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                int nextColumns = !allowTwoColumns || getWidth() < 780 ? 1
                        : getWidth() >= 860 ? 2 : activeColumns[0];
                if (nextColumns != activeColumns[0]) {
                    activeColumns[0] = nextColumns;
                    Ui.configureResponsiveForm(form, fieldLabels, fields, nextColumns);
                    form.revalidate();
                    form.repaint();
                }
            }
        });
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
