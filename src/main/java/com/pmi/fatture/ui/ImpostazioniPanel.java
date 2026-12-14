package com.pmi.fatture.ui;

import com.pmi.fatture.api.ApiServer;
import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.db.Database;
import com.pmi.fatture.db.ImpostazioniDao;
import com.pmi.fatture.service.AliquoteIva;
import com.pmi.fatture.service.BrandingImageStore;
import com.pmi.fatture.service.DocumentAppearance;
import com.pmi.fatture.service.MailService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.sql.Connection;
import java.nio.file.Path;
import java.util.List;

public class ImpostazioniPanel extends JPanel {
    private final Runnable onSettingsSaved;

    private final JComboBox<String> cbRuolo = new JComboBox<>(new String[]{"ADMIN", "OPERATORE"});
    private final JTextField txtRagione = new JTextField(26);
    private final JTextField txtPiva = new JTextField(26);
    private final JTextField txtCf = new JTextField(26);
    private final JTextField txtIndirizzo = new JTextField(26);
    private final JTextField txtCap = new JTextField(26);
    private final JTextField txtCitta = new JTextField(26);
    private final JTextField txtProvincia = new JTextField(26);
    private final JTextField txtNazione = new JTextField(26);
    private final JTextField txtEmail = new JTextField(26);
    private final JTextField txtTelefono = new JTextField(26);
    private final JTextField txtPec = new JTextField(26);
    private final JTextField txtRegimeFiscale = new JTextField(26);
    private final JTextField txtIban = new JTextField(26);
    private final JTextField txtIva = new JTextField(6);
    private final JTextField txtAliquoteIva = new JTextField(26);
    private final JTextField txtPagamento = new JTextField(26);
    private final JTextField txtLogoPath = new JTextField(24);
    private final JTextField txtFirmaPath = new JTextField(24);
    private final JTextField txtUrl = new JTextField(26);
    private final JTextField txtSmtpHost = new JTextField(26);
    private final JTextField txtSmtpPort = new JTextField(6);
    private final JTextField txtSmtpUser = new JTextField(26);
    private final JPasswordField txtSmtpPassword = new JPasswordField(26);
    private final JTextField txtSmtpSender = new JTextField(26);
    private final JComboBox<MailService.Security> cbSmtpSecurity =
            new JComboBox<>(MailService.Security.values());
    private final JLabel lblLicenza = new JLabel();
    private final JCheckBox cbApiEnabled = new JCheckBox("Abilita API HTTPS al prossimo avvio");
    private final JTextField txtApiBind = new JTextField(20);
    private final JTextField txtApiPort = new JTextField(8);
    private final JTextField txtApiToken = new JTextField(30);
    private final JTextField txtApiKeystore = new JTextField(24);
    private final JPasswordField txtApiKeystorePassword = new JPasswordField(24);

    public ImpostazioniPanel() {
        this(() -> { });
    }

    public ImpostazioniPanel(Runnable onSettingsSaved) {
        this.onSettingsSaved = onSettingsSaved;
        setLayout(new BorderLayout(0, 10));
        setBorder(new EmptyBorder(18, 24, 24, 24));
        setBackground(Ui.CANVAS);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        int r = 0;
        Ui.rigaForm(gbc, form, r++, "Ruolo applicazione", cbRuolo);
        Ui.rigaForm(gbc, form, r++, "Ragione sociale azienda", txtRagione);
        Ui.rigaForm(gbc, form, r++, "Partita IVA", txtPiva);
        Ui.rigaForm(gbc, form, r++, "Codice fiscale", txtCf);
        Ui.rigaForm(gbc, form, r++, "Indirizzo", txtIndirizzo);
        Ui.rigaForm(gbc, form, r++, "CAP", txtCap);
        Ui.rigaForm(gbc, form, r++, "Città", txtCitta);
        Ui.rigaForm(gbc, form, r++, "Provincia", txtProvincia);
        Ui.rigaForm(gbc, form, r++, "Nazione (ISO)", txtNazione);
        Ui.rigaForm(gbc, form, r++, "Email", txtEmail);
        Ui.rigaForm(gbc, form, r++, "Telefono", txtTelefono);
        Ui.rigaForm(gbc, form, r++, "PEC aziendale", txtPec);
        Ui.rigaForm(gbc, form, r++, "Regime fiscale (es. RF01)", txtRegimeFiscale);
        Ui.rigaForm(gbc, form, r++, "IBAN (per le fatture)", txtIban);
        Ui.rigaForm(gbc, form, r++, "IVA predefinita (%)", txtIva);
        Ui.rigaForm(gbc, form, r++, "Aliquote IVA disponibili (separate da ;)", txtAliquoteIva);
        Ui.rigaForm(gbc, form, r++, "Pagamento predefinito", txtPagamento);
        txtLogoPath.setEditable(false);
        txtFirmaPath.setEditable(false);
        Ui.rigaForm(gbc, form, r++, "Logo documenti (PNG/JPEG)", immaginePanel(txtLogoPath, "logo"));
        Ui.rigaForm(gbc, form, r++, "Firma grafica (PNG/JPEG)", immaginePanel(txtFirmaPath, "firma"));
        JButton layoutDocumenti = new JButton("Editor visuale del layout PDF…");
        Ui.styleSecondary(layoutDocumenti);
        layoutDocumenti.addActionListener(event -> {
            try {
                new DocumentLayoutEditorDialog(SwingUtilities.getWindowAncestor(this),
                        DocumentAppearance.load()).setVisible(true);
            } catch (RuntimeException ex) {
                Ui.error(this, "Impossibile aprire il layout documenti: " + ex.getMessage());
            }
        });
        Ui.rigaForm(gbc, form, r++, "Aspetto documenti", layoutDocumenti);
        Ui.rigaForm(gbc, form, r++, "URL servizio attivazione", txtUrl);
        Ui.rigaForm(gbc, form, r++, "Server SMTP", txtSmtpHost);
        Ui.rigaForm(gbc, form, r++, "Porta SMTP", txtSmtpPort);
        Ui.rigaForm(gbc, form, r++, "Sicurezza SMTP", cbSmtpSecurity);
        Ui.rigaForm(gbc, form, r++, "Utente SMTP", txtSmtpUser);
        Ui.rigaForm(gbc, form, r++, "Password SMTP", txtSmtpPassword);
        Ui.rigaForm(gbc, form, r++, "Email mittente", txtSmtpSender);
        Ui.rigaForm(gbc, form, r++, "API REST", cbApiEnabled);
        Ui.rigaForm(gbc, form, r++, "Indirizzo bind API", txtApiBind);
        Ui.rigaForm(gbc, form, r++, "Porta HTTPS API", txtApiPort);
        JPanel tokenPanel = new JPanel(new BorderLayout(6, 0));
        tokenPanel.add(txtApiToken, BorderLayout.CENTER);
        JButton generateToken = new JButton("Genera token");
        Ui.styleSecondary(generateToken);
        tokenPanel.add(generateToken, BorderLayout.EAST);
        Ui.rigaForm(gbc, form, r++, "Token Bearer API", tokenPanel);
        JPanel keyStorePanel = new JPanel(new BorderLayout(6, 0));
        keyStorePanel.add(txtApiKeystore, BorderLayout.CENTER);
        JButton chooseKeyStore = new JButton("Sfoglia…");
        Ui.styleSecondary(chooseKeyStore);
        keyStorePanel.add(chooseKeyStore, BorderLayout.EAST);
        Ui.rigaForm(gbc, form, r++, "Keystore PKCS12", keyStorePanel);
        Ui.rigaForm(gbc, form, r++, "Password keystore", txtApiKeystorePassword);
        cbSmtpSecurity.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof MailService.Security security) {
                    setText(switch (security) {
                        case STARTTLS -> "STARTTLS (porta 587)";
                        case SSL_TLS -> "SSL/TLS (porta 465)";
                        case NONE -> "Nessuna cifratura";
                    });
                    generateToken.addActionListener(event -> txtApiToken.setText(ApiServer.generaToken()));
                    chooseKeyStore.addActionListener(event -> {
                        JFileChooser chooser = new JFileChooser();
                        chooser.setDialogTitle("Seleziona keystore PKCS12 HTTPS");
                        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                            txtApiKeystore.setText(chooser.getSelectedFile().toPath().toAbsolutePath().toString());
                        }
                    });
                }
                return this;
            }
        });

        JPanel licenza = new JPanel(new FlowLayout(FlowLayout.LEFT));
        licenza.add(new JLabel("Licenza: "));
        licenza.add(lblLicenza);
        JButton bLicenza = new JButton("Modifica licenza…");
        licenza.add(bLicenza);
        bLicenza.addActionListener(e -> {
            ActivationDialog d = new ActivationDialog(SwingUtilities.getWindowAncestor(this));
            d.setVisible(true);
            carica();
        });

        JPanel nord = new JPanel(new BorderLayout());
        nord.add(form, BorderLayout.NORTH);
        nord.add(licenza, BorderLayout.SOUTH);
        add(new JScrollPane(nord), BorderLayout.CENTER);

        JButton bSalva = new JButton("Salva impostazioni", Ui.icon(Ui.IconName.CHECK, Color.WHITE, 15));
        Ui.stylePrimary(bSalva);
        JButton bTest = new JButton("Test connessione database", Ui.icon(Ui.IconName.DATABASE, Ui.TEXT, 15));
        Ui.styleSecondary(bTest);
        JButton bTestMail = new JButton("Test SMTP");
        Ui.styleSecondary(bTestMail);
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(bTest);
        pulsanti.add(bTestMail);
        pulsanti.add(bSalva);
        add(pulsanti, BorderLayout.SOUTH);

        bSalva.addActionListener(e -> salva());
        bTestMail.addActionListener(e -> testaSmtp(bTestMail));
        bTest.addActionListener(e -> {
            try (Connection connection = Database.conn()) {
                if (!connection.isValid(2)) {
                    throw new java.sql.SQLException("La connessione al database non è valida.");
                }
                Ui.info(this, "Connessione al database riuscita.");
            } catch (Exception ex) {
                Ui.error(this, "Connessione fallita: " + ex.getMessage());
            }
        });

        carica();
    }

    private void carica() {
        cbRuolo.setSelectedItem(AppConfig.get("app.role", "ADMIN").toUpperCase());
        txtRagione.setText(ImpostazioniDao.get("azienda.ragione_sociale", ""));
        txtPiva.setText(ImpostazioniDao.get("azienda.piva", ""));
        txtCf.setText(ImpostazioniDao.get("azienda.cf", ""));
        txtIndirizzo.setText(ImpostazioniDao.get("azienda.indirizzo", ""));
        txtCap.setText(ImpostazioniDao.get("azienda.cap", ""));
        txtCitta.setText(ImpostazioniDao.get("azienda.citta", ""));
        txtProvincia.setText(ImpostazioniDao.get("azienda.provincia", ""));
        txtNazione.setText(ImpostazioniDao.get("azienda.nazione", "IT"));
        txtEmail.setText(ImpostazioniDao.get("azienda.email", ""));
        txtTelefono.setText(ImpostazioniDao.get("azienda.telefono", ""));
        txtPec.setText(ImpostazioniDao.get("azienda.pec", ""));
        txtRegimeFiscale.setText(ImpostazioniDao.get("azienda.regime_fiscale", "RF01"));
        txtIban.setText(ImpostazioniDao.get("azienda.iban", ""));
        txtIva.setText(ImpostazioniDao.get("fatture.iva_default", "22"));
        txtAliquoteIva.setText(ImpostazioniDao.get("fatture.aliquote_iva", "22;10;5;4"));
        txtPagamento.setText(ImpostazioniDao.get("fatture.pagamento_default", ""));
        txtLogoPath.setText(ImpostazioniDao.get("documenti.logo_path", ""));
        txtFirmaPath.setText(ImpostazioniDao.get("documenti.firma_path", ""));
        aggiornaAnteprimaImmagini();
        txtUrl.setText(AppConfig.activationUrl());
        txtSmtpHost.setText(AppConfig.get("smtp.host", ""));
        txtSmtpPort.setText(AppConfig.get("smtp.port", "587"));
        txtSmtpUser.setText(AppConfig.get("smtp.username", ""));
        txtSmtpPassword.setText(AppConfig.get("smtp.password", ""));
        txtSmtpSender.setText(AppConfig.get("smtp.sender", ""));
        cbSmtpSecurity.setSelectedItem(switch (AppConfig.get("smtp.security", "STARTTLS")) {
            case "SSL_TLS" -> MailService.Security.SSL_TLS;
            case "NONE" -> MailService.Security.NONE;
            default -> MailService.Security.STARTTLS;
        });
        lblLicenza.setText(AppConfig.isActivated()
                ? "attiva (" + AppConfig.licenseKey() + ")" : "non attiva");
        cbApiEnabled.setSelected(Boolean.parseBoolean(AppConfig.get("api.enabled", "false")));
        txtApiBind.setText(AppConfig.get("api.bind", "0.0.0.0"));
        txtApiPort.setText(AppConfig.get("api.port", "8443"));
        txtApiToken.setText(AppConfig.get("api.token", ""));
        txtApiKeystore.setText(AppConfig.get("api.keystore.path", ""));
        txtApiKeystorePassword.setText(AppConfig.get("api.keystore.password", ""));
    }

    private void salva() {
        List<java.math.BigDecimal> rates;
        java.math.BigDecimal defaultRate;
        try {
            rates = AliquoteIva.parse(txtAliquoteIva.getText().trim());
            defaultRate = AliquoteIva.parse(txtIva.getText().trim()).get(0);
            if (!rates.contains(defaultRate)) {
                throw new IllegalArgumentException("L'aliquota predefinita deve essere presente nell'elenco.");
            }
        } catch (IllegalArgumentException ex) {
            Ui.error(this, ex.getMessage());
            return;
        }
        String apiToken = txtApiToken.getText();
        String apiBind = txtApiBind.getText().trim();
        String keyStore = txtApiKeystore.getText().trim();
        String keyStorePassword = new String(txtApiKeystorePassword.getPassword());
        try {
            int apiPort = Integer.parseInt(txtApiPort.getText().trim());
            if (cbApiEnabled.isSelected()) {
                if (apiBind.isBlank() || apiPort < 1 || apiPort > 65535) {
                    throw new IllegalArgumentException("Indirizzo bind o porta API non validi.");
                }
                if (apiToken.length() < 32) {
                    throw new IllegalArgumentException("Generare un token Bearer di almeno 32 caratteri.");
                }
                if (keyStore.isBlank() || keyStorePassword.isEmpty()
                        || !java.nio.file.Files.isRegularFile(java.nio.file.Path.of(keyStore))) {
                    throw new IllegalArgumentException("Selezionare un keystore PKCS12 esistente e inserirne la password.");
                }
            }
        } catch (NumberFormatException ex) {
            Ui.error(this, "La porta HTTPS API deve essere un numero.");
            return;
        } catch (IllegalArgumentException ex) {
            Ui.error(this, ex.getMessage());
            return;
        }
        AppConfig.set("app.role", String.valueOf(cbRuolo.getSelectedItem()));
        ImpostazioniDao.set("azienda.ragione_sociale", txtRagione.getText().trim());
        ImpostazioniDao.set("azienda.piva", txtPiva.getText().trim());
        ImpostazioniDao.set("azienda.cf", txtCf.getText().trim());
        ImpostazioniDao.set("azienda.indirizzo", txtIndirizzo.getText().trim());
        ImpostazioniDao.set("azienda.cap", txtCap.getText().trim());
        ImpostazioniDao.set("azienda.citta", txtCitta.getText().trim());
        ImpostazioniDao.set("azienda.provincia", txtProvincia.getText().trim());
        ImpostazioniDao.set("azienda.nazione",
                txtNazione.getText().trim().isBlank() ? "IT" : txtNazione.getText().trim().toUpperCase());
        ImpostazioniDao.set("azienda.email", txtEmail.getText().trim());
        ImpostazioniDao.set("azienda.telefono", txtTelefono.getText().trim());
        ImpostazioniDao.set("azienda.pec", txtPec.getText().trim());
        ImpostazioniDao.set("azienda.regime_fiscale",
                txtRegimeFiscale.getText().trim().isBlank() ? "RF01" : txtRegimeFiscale.getText().trim().toUpperCase());
        ImpostazioniDao.set("azienda.iban", txtIban.getText().trim());
        ImpostazioniDao.set("fatture.iva_default", AliquoteIva.format(defaultRate));
        ImpostazioniDao.set("fatture.aliquote_iva",
                String.join(";", rates.stream().map(AliquoteIva::format).toList()));
        ImpostazioniDao.set("fatture.pagamento_default", txtPagamento.getText().trim());
        ImpostazioniDao.set("documenti.logo_path", txtLogoPath.getText().trim());
        ImpostazioniDao.set("documenti.firma_path", txtFirmaPath.getText().trim());
        AppConfig.set("activation.url", txtUrl.getText().trim());
        AppConfig.set("smtp.host", txtSmtpHost.getText().trim());
        AppConfig.set("smtp.port", txtSmtpPort.getText().trim());
        AppConfig.set("smtp.username", txtSmtpUser.getText().trim());
        AppConfig.set("smtp.password", new String(txtSmtpPassword.getPassword()));
        AppConfig.set("smtp.sender", txtSmtpSender.getText().trim());
        AppConfig.set("smtp.security", ((MailService.Security) cbSmtpSecurity.getSelectedItem()).name());
        AppConfig.set("api.enabled", Boolean.toString(cbApiEnabled.isSelected()));
        AppConfig.set("api.bind", apiBind);
        AppConfig.set("api.port", txtApiPort.getText().trim());
        AppConfig.set("api.token", apiToken);
        AppConfig.set("api.keystore.path", keyStore);
        AppConfig.set("api.keystore.password", keyStorePassword);
        onSettingsSaved.run();
        Ui.info(this, "Impostazioni salvate. Proteggi l’accesso al tuo account macOS: "
                + "la configurazione locale contiene credenziali. Le modifiche API HTTPS saranno attive "
                + "al prossimo riavvio.");
    }

    private JPanel immaginePanel(JTextField path, String kind) {
        JPanel panel = new JPanel(new BorderLayout(6, 0));
        JLabel preview = new JLabel();
        preview.setHorizontalAlignment(SwingConstants.CENTER);
        preview.setPreferredSize(new Dimension(58, 46));
        preview.setBorder(BorderFactory.createLineBorder(Ui.BORDER));
        aggiornaAnteprima(preview, path, kind);
        panel.add(preview, BorderLayout.WEST);
        panel.add(path, BorderLayout.CENTER);
        JButton choose = new JButton("Carica…");
        Ui.styleSecondary(choose);
        choose.addActionListener(event -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle(kind.equals("logo") ? "Seleziona logo aziendale" : "Seleziona firma grafica");
            chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                    "Immagini PNG o JPEG", "png", "jpg", "jpeg"));
            if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
            try {
                path.setText(BrandingImageStore.importImage(chooser.getSelectedFile().toPath(), kind).toString());
                aggiornaAnteprima(preview, path, kind);
            } catch (RuntimeException ex) {
                Ui.error(this, ex.getMessage());
            }
        });
        JButton remove = new JButton("Rimuovi");
        Ui.styleSecondary(remove);
        remove.addActionListener(event -> {
            path.setText("");
            aggiornaAnteprima(preview, path, kind);
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        actions.add(choose);
        actions.add(remove);
        panel.add(actions, BorderLayout.EAST);
        return panel;
    }

    private void aggiornaAnteprimaImmagini() {
        aggiornaAnteprima(txtLogoPath, "logo");
        aggiornaAnteprima(txtFirmaPath, "firma");
    }

    private void aggiornaAnteprima(JTextField path, String kind) {
        Container parent = path.getParent();
        if (parent == null) return;
        for (Component component : parent.getComponents()) {
            if (component instanceof JLabel preview && component != path) {
                aggiornaAnteprima(preview, path, kind);
                return;
            }
        }
    }

    private static void aggiornaAnteprima(JLabel preview, JTextField path, String kind) {
        String value = path.getText().trim();
        if (value.isBlank()) {
            preview.setIcon(null);
            preview.setText("Nessuna");
            preview.setToolTipText(null);
            return;
        }
        try {
            BufferedImage image = javax.imageio.ImageIO.read(Path.of(value).toFile());
            if (image == null) throw new IOException("Formato immagine non riconosciuto.");
            int width = preview.getPreferredSize().width - 8;
            int height = preview.getPreferredSize().height - 8;
            double scale = Math.min((double) width / image.getWidth(), (double) height / image.getHeight());
            int scaledWidth = Math.max(1, (int) Math.round(image.getWidth() * scale));
            int scaledHeight = Math.max(1, (int) Math.round(image.getHeight() * scale));
            preview.setIcon(new ImageIcon(image.getScaledInstance(
                    scaledWidth, scaledHeight, Image.SCALE_SMOOTH)));
            preview.setText("");
            preview.setToolTipText((kind.equals("logo") ? "Anteprima logo: " : "Anteprima firma: ") + value);
        } catch (IOException | RuntimeException ex) {
            preview.setIcon(null);
            preview.setText("Non disponibile");
            preview.setToolTipText("Impossibile visualizzare l'immagine selezionata: " + ex.getMessage());
        }
    }

    private MailService.SmtpConfig smtpConfig() {
        int port;
        try {
            port = Integer.parseInt(txtSmtpPort.getText().trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("La porta SMTP deve essere un numero.");
        }
        return new MailService.SmtpConfig(txtSmtpHost.getText().trim(), port,
                txtSmtpUser.getText().trim(), new String(txtSmtpPassword.getPassword()),
                txtSmtpSender.getText().trim(), (MailService.Security) cbSmtpSecurity.getSelectedItem());
    }

    private void testaSmtp(JButton button) {
        MailService.SmtpConfig config;
        try {
            config = smtpConfig();
        } catch (IllegalArgumentException e) {
            Ui.error(this, e.getMessage());
            return;
        }
        button.setEnabled(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                MailService.verificaConnessione(config);
                return null;
            }

            @Override
            protected void done() {
                button.setEnabled(true);
                setCursor(Cursor.getDefaultCursor());
                try {
                    get();
                    Ui.info(ImpostazioniPanel.this, "Connessione al server SMTP riuscita.");
                } catch (Exception e) {
                    Throwable cause = e.getCause() == null ? e : e.getCause();
                    Ui.error(ImpostazioniPanel.this, "Connessione SMTP non riuscita: "
                            + (cause.getMessage() == null
                            ? cause.getClass().getSimpleName() : cause.getMessage()));
                }
            }
        }.execute();
    }
}
