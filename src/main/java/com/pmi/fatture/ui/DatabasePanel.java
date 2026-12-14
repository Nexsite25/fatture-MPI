package com.pmi.fatture.ui;

import com.pmi.fatture.db.DatabaseBackupService;
import com.pmi.fatture.db.DataImportService;
import com.pmi.fatture.db.InvoiceXMigrationService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

final class DatabasePanel extends JPanel {
    private final JButton exportBackup = new JButton("Esporta backup");
    private final JButton importBackup = new JButton("Importa database");
    private final JButton importInvoiceX = new JButton("Importa dati InvoiceX");
    private final JButton importData = new JButton("Importa anagrafica");
    private final JLabel status = new JLabel(" ");
    private final Runnable onRestore;

    DatabasePanel(Runnable onRestore) {
        this.onRestore = onRestore;
        setLayout(new BorderLayout(0, 18));
        setBorder(new EmptyBorder(22, 26, 26, 26));
        setBackground(Ui.CANVAS);

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        JLabel heading = new JLabel("Backup e ripristino");
        heading.setForeground(Ui.TEXT);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 17f));
        JLabel description = new JLabel("<html>Gestisci backup completi oppure aggiungi anagrafiche "
                + "da file tabellari. Per un dump InvoiceX incompleto, importa solo i dati aziendali "
                + "compatibili.</html>");
        description.setForeground(Ui.MUTED);
        description.setFont(description.getFont().deriveFont(12f));
        description.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel actions = new JPanel(new GridLayout(1, 2, 14, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        actions.setMaximumSize(new Dimension(760, 150));
        actions.add(actionCard("Importa un backup", "Seleziona un file SQL completo. "
                        + "I dati correnti verranno sostituiti.", importBackup));
        actions.add(actionCard("Esporta una copia", "Salva una copia completa del database "
                        + "in un file SQL.", exportBackup));
        JPanel invoiceXAction = actionCard("Migrazione parziale da InvoiceX",
                "Importa profilo aziendale, IBAN univoco e aliquote IVA nei soli campi vuoti. "
                        + "Non importa documenti orfani e non crea fornitori fittizi.",
                importInvoiceX);
        invoiceXAction.setAlignmentX(Component.LEFT_ALIGNMENT);
        invoiceXAction.setMaximumSize(new Dimension(760, 140));
        JPanel dataAction = actionCard("Importazione dati da file",
                "Aggiunge clienti, fornitori o prodotti da CSV, TSV, Excel o JSON. "
                        + "I record già presenti vengono ignorati.",
                importData);
        dataAction.setAlignmentX(Component.LEFT_ALIGNMENT);
        dataAction.setMaximumSize(new Dimension(760, 140));

        JPanel warning = new JPanel(new BorderLayout(10, 0));
        warning.setOpaque(true);
        warning.setBackground(new Color(255, 248, 230));
        warning.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(239, 220, 166)),
                new EmptyBorder(13, 15, 13, 15)));
        warning.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel warningIcon = new JLabel("!");
        warningIcon.setForeground(new Color(153, 105, 18));
        warningIcon.setFont(warningIcon.getFont().deriveFont(Font.BOLD, 16f));
        JLabel warningText = new JLabel("<html><b>Attenzione</b><br>Il ripristino sostituisce i dati "
                + "presenti nel database. Prima dell'operazione viene creata una copia automatica "
                + "nella cartella:<br>" + DatabaseBackupService.backupDirectory() + "</html>");
        warningText.setForeground(new Color(105, 81, 32));
        warningText.setFont(warningText.getFont().deriveFont(12f));
        warning.add(warningIcon, BorderLayout.WEST);
        warning.add(warningText, BorderLayout.CENTER);

        status.setForeground(Ui.MUTED);
        status.setFont(status.getFont().deriveFont(11f));
        status.setAlignmentX(Component.LEFT_ALIGNMENT);

        content.add(heading);
        content.add(Box.createVerticalStrut(6));
        content.add(description);
        content.add(Box.createVerticalStrut(22));
        content.add(actions);
        content.add(Box.createVerticalStrut(14));
        content.add(invoiceXAction);
        content.add(Box.createVerticalStrut(14));
        content.add(dataAction);
        content.add(Box.createVerticalStrut(18));
        content.add(warning);
        content.add(Box.createVerticalStrut(12));
        content.add(status);
        add(content, BorderLayout.NORTH);

        Ui.stylePrimary(importBackup);
        Ui.styleSecondary(exportBackup);
        Ui.styleSecondary(importInvoiceX);
        Ui.styleSecondary(importData);
        importBackup.addActionListener(event -> chooseBackupToRestore());
        exportBackup.addActionListener(event -> chooseBackupDestination());
        importInvoiceX.addActionListener(event -> chooseInvoiceXDump());
        importData.addActionListener(event -> chooseDataToImport());
    }

    private JPanel actionCard(String title, String description, JButton action) {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER),
                new EmptyBorder(16, 17, 16, 17)));
        JLabel cardTitle = new JLabel(title);
        cardTitle.setForeground(Ui.TEXT);
        cardTitle.setFont(cardTitle.getFont().deriveFont(Font.BOLD, 13f));
        JLabel cardDescription = new JLabel("<html>" + description + "</html>");
        cardDescription.setForeground(Ui.MUTED);
        cardDescription.setFont(cardDescription.getFont().deriveFont(11f));
        card.add(cardTitle, BorderLayout.NORTH);
        card.add(cardDescription, BorderLayout.CENTER);
        card.add(action, BorderLayout.SOUTH);
        return card;
    }

    private void chooseBackupDestination() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Esporta backup del database");
        chooser.setFileFilter(new FileNameExtensionFilter("Backup SQL (*.sql)", "sql"));
        chooser.setSelectedFile(new File(DatabaseBackupService.suggestedFileName()));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path destination = chooser.getSelectedFile().toPath();
        if (!destination.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".sql")) {
            destination = destination.resolveSibling(destination.getFileName() + ".sql");
        }
        if (Files.exists(destination) && !Ui.conferma(this, "Il file esiste già. Sovrascriverlo?")) return;
        Path selectedDestination = destination;
        runBackupTask("Esportazione in corso…", () -> {
            DatabaseBackupService.createBackup(selectedDestination);
            return selectedDestination;
        }, path -> {
            status.setText("Backup esportato: " + path.getFileName());
            Ui.info(this, "Backup esportato correttamente:\n" + path);
        });
    }

    private void chooseBackupToRestore() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Seleziona il backup SQL da ripristinare");
        chooser.setFileFilter(new FileNameExtensionFilter("Backup SQL (*.sql)", "sql"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path source = chooser.getSelectedFile().toPath();
        if (!Ui.conferma(this, "Il ripristino sostituirà i dati del database corrente.\n"
                + "Prima verrà creata una copia automatica in:\n"
                + DatabaseBackupService.backupDirectory()
                + "\n\nVuoi continuare?")) return;
        runBackupTask("Ripristino in corso…", () -> DatabaseBackupService.restore(source), safetyCopy -> {
            status.setText("Database ripristinato. Copia precedente: " + safetyCopy.getFileName());
            onRestore.run();
            Ui.info(this, "Database ripristinato correttamente.\n"
                    + "Copia di sicurezza: " + safetyCopy);
        });
    }

    private void chooseInvoiceXDump() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Seleziona il dump InvoiceX");
        chooser.setFileFilter(new FileNameExtensionFilter("Dump SQL (*.sql)", "sql"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path source = chooser.getSelectedFile().toPath();
        if (!Ui.conferma(this, "Verranno importati solo profilo aziendale, un eventuale IBAN "
                + "univoco e aliquote IVA, esclusivamente nei campi attualmente vuoti. "
                + "I dati già presenti non verranno sovrascritti. Fatture e documenti senza "
                + "anagrafiche complete verranno esclusi. Continuare?")) return;

        setActionsEnabled(false);
        status.setText("Importazione dati aziendali InvoiceX in corso…");
        new SwingWorker<InvoiceXMigrationService.MigrationResult, Void>() {
            @Override
            protected InvoiceXMigrationService.MigrationResult doInBackground() throws Exception {
                return InvoiceXMigrationService.importCompanySettings(source);
            }

            @Override
            protected void done() {
                setActionsEnabled(true);
                try {
                    InvoiceXMigrationService.MigrationResult result = get();
                    status.setText("Dati aziendali importati: " + result.importedSettings().size()
                            + "; già configurati: " + result.unchangedSettings().size() + ".");
                    onRestore.run();
                    Ui.info(DatabasePanel.this,
                            "Migrazione parziale completata.\n"
                                    + "Impostazioni importate: " + result.importedSettings().size() + ".\n"
                                    + "Impostazioni già configurate e mantenute: "
                                    + result.unchangedSettings().size() + ".\n"
                                    + "Fatture e documenti non collegabili non sono stati importati.");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    status.setText("Importazione interrotta.");
                    Ui.error(DatabasePanel.this, "Importazione InvoiceX interrotta.");
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause() == null ? exception : exception.getCause();
                    status.setText("Importazione non riuscita.");
                    Ui.error(DatabasePanel.this,
                            "Importazione InvoiceX non riuscita: " + cause.getMessage());
                }
            }
        }.execute();
    }

    private void chooseDataToImport() {
        DataImportService.Entity entity = (DataImportService.Entity) JOptionPane.showInputDialog(
                this, "Quale tipo di dati vuoi aggiungere?", "Importa dati",
                JOptionPane.QUESTION_MESSAGE, null, DataImportService.Entity.values(),
                DataImportService.Entity.CLIENTI);
        if (entity == null) return;

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Seleziona il file da importare");
        chooser.setFileFilter(new FileNameExtensionFilter(
                "CSV, TSV, Excel o JSON (*.csv, *.tsv, *.txt, *.xlsx, *.xls, *.xlsm, *.json)",
                "csv", "tsv", "txt", "xlsx", "xls", "xlsm", "json"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path source = chooser.getSelectedFile().toPath();
        if (!Ui.conferma(this, "I dati validi verranno aggiunti senza sostituire quelli esistenti. "
                + "Le righe con identificativi già presenti verranno ignorate. Continuare?")) return;

        setActionsEnabled(false);
        status.setText("Importazione in corso…");
        new SwingWorker<DataImportService.ImportResult, Void>() {
            @Override
            protected DataImportService.ImportResult doInBackground() throws Exception {
                return DataImportService.importFile(source, entity);
            }

            @Override
            protected void done() {
                setActionsEnabled(true);
                try {
                    DataImportService.ImportResult result = get();
                    status.setText("Importati: " + result.imported() + "; già presenti: "
                            + result.skipped() + ".");
                    onRestore.run();
                    Ui.info(DatabasePanel.this, "Importazione completata.\n"
                            + "Nuovi record: " + result.imported() + ".\n"
                            + "Record già presenti ignorati: " + result.skipped() + ".");
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    status.setText("Importazione interrotta.");
                    Ui.error(DatabasePanel.this, "Importazione interrotta.");
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause() == null ? exception : exception.getCause();
                    status.setText("Importazione non riuscita.");
                    Ui.error(DatabasePanel.this, "Importazione non riuscita: " + cause.getMessage());
                }
            }
        }.execute();
    }

    private void setActionsEnabled(boolean enabled) {
        exportBackup.setEnabled(enabled);
        importBackup.setEnabled(enabled);
        importInvoiceX.setEnabled(enabled);
        importData.setEnabled(enabled);
    }

    private void runBackupTask(String progress, BackupOperation operation,
                               Consumer<Path> onSuccess) {
        setActionsEnabled(false);
        status.setText(progress);
        new SwingWorker<Path, Void>() {
            @Override
            protected Path doInBackground() throws Exception {
                return operation.run();
            }

            @Override
            protected void done() {
                setActionsEnabled(true);
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    status.setText("Operazione interrotta.");
                    Ui.error(DatabasePanel.this, "Operazione sul database interrotta.");
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause() == null ? exception : exception.getCause();
                    status.setText("Operazione non riuscita.");
                    Ui.error(DatabasePanel.this,
                            "Operazione sul database non riuscita: " + cause.getMessage());
                }
            }
        }.execute();
    }

    @FunctionalInterface
    private interface BackupOperation {
        Path run() throws Exception;
    }
}
