package com.pmi.fatture.ui;

import com.pmi.fatture.config.AppConfig;

import javax.swing.*;
import java.awt.*;
import javax.swing.border.EmptyBorder;
import java.sql.Connection;
import java.sql.DriverManager;

/** Wizard di installazione: configurazione MySQL oppure database embedded H2. */
public class DbSetupDialog extends JDialog {

    private final JComboBox<String> engine = new JComboBox<>(new String[]{
            "MySQL / MariaDB", "H2 embedded (senza server)"
    });
    private final JTextField txtHost = new JTextField("localhost", 18);
    private final JTextField txtPorta = new JTextField("3306", 6);
    private final JTextField txtDb = new JTextField("fatturazione", 14);
    private final JTextField txtUser = new JTextField("root", 14);
    private final JPasswordField txtPassword = new JPasswordField(14);
    private final JLabel lblStato = new JLabel(" ");
    private boolean configured = false;

    public DbSetupDialog(Window owner) {
        super(owner, "Installazione — Configurazione database", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, form, 0, "Motore database", engine);
        Ui.rigaForm(gbc, form, 1, "Host MySQL *", txtHost);
        Ui.rigaForm(gbc, form, 2, "Porta *", txtPorta);
        Ui.rigaForm(gbc, form, 3, "Nome database", txtDb);
        Ui.rigaForm(gbc, form, 4, "Utente *", txtUser);
        Ui.rigaForm(gbc, form, 5, "Password", txtPassword);
        engine.addActionListener(e -> aggiornaCampi());
        aggiornaCampi();

        JButton bTest = new JButton("Test connessione e salva");
        Ui.stylePrimary(bTest);
        JButton bAnnulla = new JButton("Annulla");
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(bAnnulla);
        pulsanti.add(bTest);

        bAnnulla.addActionListener(e -> dispose());
        bTest.addActionListener(e -> testaESalva());

        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setBorder(new EmptyBorder(14, 16, 14, 16));
        JLabel intro = new JLabel("<html>Benvenuto in <b>Fatture PMI</b>.<br>"
                + "Scegli MySQL/MariaDB oppure H2 embedded per uso monoutente.<br>"
                + "Il database e le tabelle verranno creati automaticamente.</html>");
        p.add(intro, BorderLayout.NORTH);
        p.add(form, BorderLayout.CENTER);
        JPanel sud = new JPanel(new BorderLayout());
        sud.add(lblStato, BorderLayout.CENTER);
        sud.add(pulsanti, BorderLayout.EAST);
        p.add(sud, BorderLayout.SOUTH);

        getContentPane().add(p);
        pack();
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(bTest);
    }

    private boolean isH2() {
        return engine.getSelectedIndex() == 1;
    }

    private void aggiornaCampi() {
        boolean mysql = !isH2();
        txtHost.setEnabled(mysql);
        txtPorta.setEnabled(mysql);
        txtUser.setEnabled(mysql);
        txtPassword.setEnabled(mysql);
    }

    private void testaESalva() {
        lblStato.setForeground(new Color(180, 120, 0));
        lblStato.setText("Connessione in corso…");
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            if (isH2()) {
                String name = txtDb.getText().trim().isEmpty() ? "fatturazione" : txtDb.getText().trim();
                AppConfig.set("db.engine", "h2");
                AppConfig.set("db.name", name);
                AppConfig.set("db.host", "embedded");
                AppConfig.set("db.port", "0");
                AppConfig.set("db.user", "sa");
                AppConfig.set("db.password", "");
                try (Connection ignored = DriverManager.getConnection(AppConfig.dbUrl(), "sa", "")) {
                    configured = true;
                    dispose();
                }
            } else {
                String url = "jdbc:mysql://" + txtHost.getText().trim() + ":" + txtPorta.getText().trim()
                        + "/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Europe/Rome";
                try (Connection ignored = DriverManager.getConnection(url, txtUser.getText().trim(),
                        new String(txtPassword.getPassword()))) {
                    AppConfig.set("db.engine", "mysql");
                    AppConfig.set("db.host", txtHost.getText().trim());
                    AppConfig.set("db.port", txtPorta.getText().trim());
                    AppConfig.set("db.name", txtDb.getText().trim().isEmpty() ? "fatturazione" : txtDb.getText().trim());
                    AppConfig.set("db.user", txtUser.getText().trim());
                    AppConfig.set("db.password", new String(txtPassword.getPassword()));
                    configured = true;
                    dispose();
                }
            }
        } catch (Exception ex) {
            lblStato.setForeground(new Color(180, 30, 30));
            lblStato.setText("Connessione fallita: " + ex.getMessage());
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    public boolean isConfigured() {
        return configured;
    }
}
