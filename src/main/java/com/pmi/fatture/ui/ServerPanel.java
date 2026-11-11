package com.pmi.fatture.ui;

import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.config.AppConfig.ServerProfile;
import com.pmi.fatture.db.Database;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

final class ServerPanel extends JPanel {
    private final Runnable onConnected;
    private final List<ServerProfile> profiles = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Server", "Host", "Database", "Stato"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JButton add = new JButton("Aggiungi server");
    private final JButton edit = new JButton("Modifica");
    private final JButton remove = new JButton("Rimuovi");
    private final JButton connect = new JButton("Connetti / Attiva");

    ServerPanel(Runnable onConnected) {
        this.onConnected = onConnected;
        setLayout(new BorderLayout(0, 10));
        setBackground(Ui.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 20, 20));

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        Ui.stylePrimary(connect);
        Ui.styleSecondary(add);
        Ui.styleSecondary(edit);
        Ui.styleSecondary(remove);
        toolbar.add(add);
        toolbar.add(edit);
        toolbar.add(remove);
        toolbar.add(connect);
        add(toolbar, BorderLayout.NORTH);

        Ui.styleTable(table);
        JScrollPane tableScroll = new JScrollPane(table);
        Ui.styleScroll(tableScroll);
        add(tableScroll, BorderLayout.CENTER);

        JLabel note = new JLabel("Le credenziali sono conservate nel file locale ~/.fatturazione/config.properties.");
        note.setForeground(Ui.MUTED);
        add(note, BorderLayout.SOUTH);

        add.addActionListener(event -> aggiungi());
        edit.addActionListener(event -> modifica());
        remove.addActionListener(event -> rimuovi());
        connect.addActionListener(event -> attivaSelezionato());
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2) attivaSelezionato();
            }
        });
        refresh();
    }

    void refresh() {
        List<ServerProfile> configured = AppConfig.serverProfiles();
        if (configured.isEmpty()) {
            ServerProfile legacy = AppConfig.activeServerProfile();
            AppConfig.saveServerProfiles(List.of(legacy), legacy.id());
            configured = AppConfig.serverProfiles();
        }
        profiles.clear();
        profiles.addAll(configured);
        model.setRowCount(0);
        String activeId = AppConfig.activeServerProfile().id();
        for (ServerProfile profile : profiles) {
            model.addRow(new Object[]{profile.name(), profile.host() + ":" + profile.port(),
                    profile.database(), profile.id().equals(activeId) ? "Attivo" : ""});
        }
    }

    private void aggiungi() {
        ServerProfile profile = modificaProfilo(null);
        if (profile == null) return;
        List<ServerProfile> updated = new ArrayList<>(profiles);
        updated.add(profile);
        salvaProfili(updated, AppConfig.activeServerProfile().id());
    }

    private void modifica() {
        int index = selectedIndex();
        if (index < 0) return;
        List<ServerProfile> previousProfiles = List.copyOf(profiles);
        ServerProfile current = profiles.get(index);
        ServerProfile updatedProfile = modificaProfilo(current);
        if (updatedProfile == null) return;
        List<ServerProfile> updated = new ArrayList<>(profiles);
        updated.set(index, updatedProfile);
        if (!salvaProfili(updated, AppConfig.activeServerProfile().id())) return;
        if (current.id().equals(AppConfig.activeServerProfile().id())) {
            attiva(updatedProfile, previousProfiles);
        }
    }

    private void rimuovi() {
        int index = selectedIndex();
        if (index < 0) return;
        ServerProfile selected = profiles.get(index);
        if (profiles.size() == 1) {
            Ui.info(this, "Deve rimanere configurato almeno un server.");
            return;
        }
        if (selected.id().equals(AppConfig.activeServerProfile().id())) {
            Ui.info(this, "Connettersi a un altro server prima di rimuovere quello attivo.");
            return;
        }
        if (!Ui.conferma(this, "Rimuovere il profilo \"" + selected.name() + "\"?")) return;
        List<ServerProfile> updated = new ArrayList<>(profiles);
        updated.remove(index);
        salvaProfili(updated, AppConfig.activeServerProfile().id());
    }

    private void attivaSelezionato() {
        int index = selectedIndex();
        if (index >= 0) attiva(profiles.get(index));
    }

    private void attiva(ServerProfile profile) {
        attiva(profile, null);
    }

    private void attiva(ServerProfile profile, List<ServerProfile> rollbackProfiles) {
        setBusy(true);
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                Database.switchServer(profile);
                SwingUtilities.invokeLater(() -> {
                    setBusy(false);
                    refresh();
                    onConnected.run();
                    Ui.info(ServerPanel.this, "Connessione al server \"" + profile.name() + "\" attivata.");
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    setBusy(false);
                    mostraErroreAttivazione(profile, rollbackProfiles, ex);
                });
            }
        });
    }

    private void mostraErroreAttivazione(ServerProfile profile, List<ServerProfile> rollbackProfiles,
                                         Throwable cause) {
        String message = "Impossibile attivare il server: " + cause.getMessage();
        if (rollbackProfiles != null) {
            try {
                AppConfig.saveServerProfiles(rollbackProfiles, profile.id());
                refresh();
            } catch (RuntimeException rollbackError) {
                message += "\nNon è stato possibile ripristinare il profilo precedente: "
                        + rollbackError.getMessage();
            }
        }
        Ui.error(this, message);
    }

    private boolean salvaProfili(List<ServerProfile> updated, String activeId) {
        try {
            AppConfig.saveServerProfiles(updated, activeId);
            refresh();
            return true;
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile salvare i profili server: " + ex.getMessage());
            return false;
        }
    }

    private ServerProfile modificaProfilo(ServerProfile original) {
        JTextField name = new JTextField(original == null ? "" : original.name(), 20);
        JTextField host = new JTextField(original == null ? "localhost" : original.host(), 20);
        JTextField port = new JTextField(original == null ? "3306" : original.port(), 8);
        JTextField database = new JTextField(
                original == null ? "fatturazione" : original.database(), 20);
        JTextField user = new JTextField(original == null ? "root" : original.user(), 20);
        JPasswordField password = new JPasswordField(original == null ? "" : original.password(), 20);
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 6));
        form.add(new JLabel("Nome profilo"));
        form.add(name);
        form.add(new JLabel("Host"));
        form.add(host);
        form.add(new JLabel("Porta"));
        form.add(port);
        form.add(new JLabel("Database"));
        form.add(database);
        form.add(new JLabel("Utente"));
        form.add(user);
        form.add(new JLabel("Password"));
        form.add(password);
        if (JOptionPane.showConfirmDialog(this, form,
                original == null ? "Aggiungi server" : "Modifica server",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) {
            return null;
        }
        try {
            int parsedPort = Integer.parseInt(port.getText().trim());
            if (parsedPort < 1 || parsedPort > 65535) throw new NumberFormatException();
            String profileName = name.getText().trim();
            if (profileName.isBlank()) throw new IllegalArgumentException("Inserire il nome del server.");
            String profileHost = host.getText().trim();
            String profileDatabase = database.getText().trim();
            String profileUser = user.getText().trim();
            String profilePassword = new String(password.getPassword());
            return original == null
                    ? ServerProfile.create(profileName, profileHost, Integer.toString(parsedPort),
                            profileDatabase, profileUser, profilePassword)
                    : new ServerProfile(original.id(), profileName, profileHost, Integer.toString(parsedPort),
                            profileDatabase, profileUser, profilePassword);
        } catch (NumberFormatException ex) {
            Ui.error(this, "La porta deve essere un numero compreso tra 1 e 65535.");
        } catch (IllegalArgumentException ex) {
            Ui.error(this, "Dati server non validi: " + ex.getMessage());
        }
        return null;
    }

    private int selectedIndex() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Ui.info(this, "Selezionare un profilo server.");
            return -1;
        }
        return table.convertRowIndexToModel(row);
    }

    private void setBusy(boolean busy) {
        add.setEnabled(!busy);
        edit.setEnabled(!busy);
        remove.setEnabled(!busy);
        connect.setEnabled(!busy);
        table.setEnabled(!busy);
    }
}
