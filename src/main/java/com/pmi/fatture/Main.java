package com.pmi.fatture;

import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.api.ApiServer;
import com.pmi.fatture.db.Database;
import com.pmi.fatture.service.BackupScheduler;
import com.pmi.fatture.ui.ActivationDialog;
import com.pmi.fatture.ui.DbSetupDialog;
import com.pmi.fatture.ui.MainFrame;
import com.pmi.fatture.ui.Ui;

import javax.swing.*;

public class Main {

    public static void main(String[] args) {
        Ui.applyTheme();
        SwingUtilities.invokeLater(Main::avvia);
    }

    private static void avvia() {
        // 1) Installazione: configurazione connessione MySQL (primo avvio)
        if (!AppConfig.dbConfigured()) {
            DbSetupDialog d = new DbSetupDialog(null);
            d.setVisible(true);
            if (!d.isConfigured()) System.exit(0);
        }

        // 2) Connessione al database, con possibilità di riconfigurazione
        while (true) {
            try {
                Database.init();
                break;
            } catch (RuntimeException ex) {
                int r = JOptionPane.showConfirmDialog(null,
                        "Connessione al database non riuscita:\n" + ex.getMessage()
                                + "\n\nVuoi riconfigurare la connessione?",
                        "Errore database", JOptionPane.YES_NO_OPTION, JOptionPane.ERROR_MESSAGE);
                if (r != JOptionPane.YES_OPTION) System.exit(1);
                AppConfig.remove("db.host");
                DbSetupDialog d = new DbSetupDialog(null);
                d.setVisible(true);
                if (!d.isConfigured()) System.exit(0);
            }
        }

        // 3) Attivazione licenza (Internet richiesta per l'attivazione online)
        if (!AppConfig.isActivated()) {
            ActivationDialog a = new ActivationDialog(null);
            a.setVisible(true);
            if (!a.isActivated()) System.exit(0);
        }

        try {
            ApiServer.startIfEnabled();
        } catch (RuntimeException ex) {
            Ui.error(null, "API HTTPS non avviata: " + ex.getMessage()
                    + "\nLa gestione desktop rimane disponibile.");
        }
        BackupScheduler.startIfEnabled();
        new MainFrame().setVisible(true);
    }
}
