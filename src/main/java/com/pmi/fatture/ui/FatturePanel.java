package com.pmi.fatture.ui;

import com.pmi.fatture.db.FatturaDao;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.service.MailService;
import com.pmi.fatture.service.PdfExporter;
import com.pmi.fatture.service.ExcelExporter;
import com.pmi.fatture.service.InvoiceHtml;
import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class FatturePanel extends CrudPanel<Fattura> {

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private final JTextField dateFromField = filterField("Da (gg-mm-aaaa)", 12);
    private final JTextField dateToField = filterField("A (gg-mm-aaaa)", 12);
    private final JTextField timeFromField = filterField("Da (hh:mm)", 8);
    private final JTextField timeToField = filterField("A (hh:mm)", 8);
    private final JComboBox<String> statusFilter =
            new JComboBox<>(new String[]{"Tutte", "Emesse / non pagate", "Pagate", "In scadenza", "Scadute"});
    private final JComboBox<String> sortFilter = new JComboBox<>(new String[]{
            "Data emissione: recenti", "Data emissione: meno recenti", "Importo: crescente",
            "Importo: decrescente", "Priorità incasso"
    });
    private LocalDate appliedDateFrom;
    private LocalDate appliedDateTo;
    private LocalTime appliedTimeFrom;
    private LocalTime appliedTimeTo;
    private JButton payButton;
    private JButton pdfButton;
    private JButton emailButton;

    public FatturePanel() {
        super("Fatture", new String[]{
                "Numero", "Data fattura", "Scadenza", "Ora emissione", "Cliente", "Stato", "Tempistica", "Totale"
        });
        attachRowMenu();
        configureFilters();
    }

    @Override
    protected void addExtraButtons(JToolBar bar) {
        JButton bAnteprima = new JButton("Stampa", Ui.icon(Ui.IconName.PRINT, Ui.TEXT, 15));
        pdfButton = new JButton("Esporta PDF", Ui.icon(Ui.IconName.PDF, Ui.TEXT, 15));
        JButton bExcel = new JButton("Esporta Excel");
        emailButton = new JButton("Invia email", Ui.icon(Ui.IconName.EMAIL, Ui.TEXT, 15));
        payButton = new JButton("Segna pagata", Ui.icon(Ui.IconName.CHECK, new Color(31, 142, 99), 15));
        JButton bPdf = pdfButton;
        JButton bEmail = emailButton;
        JButton bPaga = payButton;
        Ui.styleSecondary(bAnteprima);
        Ui.styleSecondary(bPdf);
        Ui.styleSecondary(bExcel);
        Ui.styleSecondary(bEmail);
        Ui.styleSecondary(bPaga);
        bar.add(bAnteprima);
        bar.add(bPdf);
        bar.add(bExcel);
        bar.add(bEmail);
        bar.add(bPaga);
        JButton bDuplica = new JButton("Duplica");
        Ui.styleSecondary(bDuplica);
        bar.add(bDuplica);

        bAnteprima.addActionListener(e -> {
            Fattura f = selectedItem();
            if (f != null) loadDetailedInvoice(f.getId(), (detailed, html) ->
                    new FatturaViewDialog(SwingUtilities.getWindowAncestor(this), detailed, html).setVisible(true));
        });
        bPdf.addActionListener(e -> {
            Fattura f = selectedItem();
            if (f != null) esportaPdf(f);
        });
        bExcel.addActionListener(e -> {
            Fattura f = selectedItem();
            if (f != null) esportaExcel(f);
        });
        bEmail.addActionListener(e -> inviaEmail());
        bDuplica.addActionListener(e -> duplicaSelezionata());
        bPaga.addActionListener(e -> {
            Fattura f = selectedItem();
            if (f == null) return;
            boolean pagare = !Fattura.PAGATA.equals(f.getStato());
            if (Ui.conferma(this, pagare
                    ? "Segnare la fattura " + f.numeroFormattato() + " come PAGATA?"
                    : "Riportare la fattura " + f.numeroFormattato() + " allo stato EMESSA?")) {
                setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
                AppExecutors.virtualExecutor().submit(() -> {
                    try {
                        FatturaDao.segnaPagata(f.getId(), pagare);
                        SwingUtilities.invokeLater(() -> {
                            setCursor(Cursor.getDefaultCursor());
                            refresh();
                        });
                    } catch (RuntimeException ex) {
                        SwingUtilities.invokeLater(() -> {
                            setCursor(Cursor.getDefaultCursor());
                            Ui.error(this, "Aggiornamento pagamento non riuscito: " + ex.getMessage());
                        });
                    }
                });
            }
        });
    }

    private void attachRowMenu() {
        JPopupMenu menu = new JPopupMenu();
        JMenuItem payItem = new JMenuItem("Segna pagata");
        JMenuItem pdfItem = new JMenuItem("Esporta PDF");
        JMenuItem emailItem = new JMenuItem("Invia email");
        menu.add(payItem);
        menu.add(pdfItem);
        menu.add(emailItem);
        payItem.addActionListener(e -> payButton.doClick());
        pdfItem.addActionListener(e -> pdfButton.doClick());
        emailItem.addActionListener(e -> emailButton.doClick());
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            private void selectRow(java.awt.event.MouseEvent event) {
                int row = table.rowAtPoint(event.getPoint());
                if (row >= 0) table.setRowSelectionInterval(row, row);
                Fattura selected = selectedItem();
                payItem.setText(selected != null && Fattura.PAGATA.equals(selected.getStato())
                        ? "Riapri fattura" : "Segna pagata");
            }
            @Override public void mousePressed(java.awt.event.MouseEvent event) {
                if (event.isPopupTrigger()) selectRow(event);
            }
            @Override public void mouseReleased(java.awt.event.MouseEvent event) {
                if (event.isPopupTrigger()) {
                    selectRow(event);
                    if (selectedItem() != null) menu.show(table, event.getX(), event.getY());
                }
            }
        });
    }

    private void configureFilters() {
        JPanel dates = filterRow();
        JPanel options = filterRow();

        JLabel dateLabel = filterLabel("Data fattura");
        JLabel timeLabel = filterLabel("Ora emissione");
        dates.add(dateLabel);
        dates.add(dateFromField);
        dates.add(new JLabel("—"));
        dates.add(dateToField);
        dates.add(Box.createHorizontalStrut(5));
        dates.add(timeLabel);
        dates.add(timeFromField);
        dates.add(new JLabel("—"));
        dates.add(timeToField);
        options.add(statusFilter);
        options.add(sortFilter);

        JButton apply = new JButton("Applica");
        Ui.stylePrimary(apply);
        JButton clear = new JButton("Pulisci");
        Ui.styleSecondary(clear);
        options.add(apply);
        options.add(clear);
        filterBar.setLayout(new BoxLayout(filterBar, BoxLayout.Y_AXIS));
        filterBar.add(dates);
        filterBar.add(options);
        filterBar.setVisible(true);

        apply.addActionListener(e -> applyFilters());
        clear.addActionListener(e -> {
            dateFromField.setText("");
            dateToField.setText("");
            timeFromField.setText("");
            timeToField.setText("");
            appliedDateFrom = null;
            appliedDateTo = null;
            appliedTimeFrom = null;
            appliedTimeTo = null;
            statusFilter.setSelectedIndex(0);
            sortFilter.setSelectedIndex(0);
            refresh();
        });
        statusFilter.addActionListener(e -> refresh());
        sortFilter.addActionListener(e -> refresh());
    }

    private void applyFilters() {
        try {
            LocalDate dateFrom = parseDate(dateFromField.getText());
            LocalDate dateTo = parseDate(dateToField.getText());
            LocalTime timeFrom = parseTime(timeFromField.getText());
            LocalTime timeTo = parseTime(timeToField.getText());
            if (dateFrom != null && dateTo != null && dateFrom.isAfter(dateTo)) {
                throw new IllegalArgumentException("La data iniziale deve precedere quella finale.");
            }
            if (timeFrom != null && timeTo != null && timeFrom.isAfter(timeTo)) {
                throw new IllegalArgumentException("L’ora iniziale deve precedere quella finale.");
            }
            appliedDateFrom = dateFrom;
            appliedDateTo = dateTo;
            appliedTimeFrom = timeFrom;
            appliedTimeTo = timeTo;
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, "Intervallo non valido: " + ex.getMessage()
                    + "\nData: gg-mm-aaaa • Ora: HH:mm");
        }
    }

    private static LocalDate parseDate(String value) {
        if (value.isBlank()) return null;
        return LocalDate.parse(value.trim(), DateTimeFormatter.ofPattern("d-M-uuuu"));
    }

    private static LocalTime parseTime(String value) {
        if (value.isBlank()) return null;
        return LocalTime.parse(value.trim(), TIME_FORMAT);
    }

    private static JTextField filterField(String placeholder, int columns) {
        JTextField field = new JTextField(columns);
        field.putClientProperty("JTextField.placeholderText", placeholder);
        field.setToolTipText(placeholder);
        return field;
    }

    private static JLabel filterLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(Ui.MUTED);
        label.setFont(label.getFont().deriveFont(11f));
        return label;
    }

    private static JPanel filterRow() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 2));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        return row;
    }

    @Override
    protected List<Fattura> load() {
        String status = switch (statusFilter.getSelectedIndex()) {
            case 1 -> Fattura.EMESSA;
            case 2 -> Fattura.PAGATA;
            default -> null;
        };
        FatturaDao.SortOrder sortOrder = switch (sortFilter.getSelectedIndex()) {
            case 1 -> FatturaDao.SortOrder.ISSUED_OLDEST;
            case 2 -> FatturaDao.SortOrder.AMOUNT_ASC;
            case 3 -> FatturaDao.SortOrder.AMOUNT_DESC;
            case 4 -> FatturaDao.SortOrder.COLLECTION_TIMING;
            default -> FatturaDao.SortOrder.ISSUED_NEWEST;
        };
        List<Fattura> invoices = FatturaDao.findAll(appliedDateFrom, appliedDateTo,
                appliedTimeFrom, appliedTimeTo, status, sortOrder);
        int selected = statusFilter.getSelectedIndex();
        if (selected < 3) return invoices;
        LocalDate today = LocalDate.now();
        return invoices.stream().filter(invoice -> {
            String label = StatoOperativo.etichetta(
                    Fattura.PAGATA.equals(invoice.getStato()), invoice.getDataScadenza(), today);
            return selected == 3 ? "In scadenza".equals(label) : "Scaduta".equals(label);
        }).toList();
    }

    @Override
    protected Object[] row(Fattura f) {
        String issuedTime = f.getEmessaIl() == null ? "N/D" : f.getEmessaIl().format(TIME_FORMAT);
        String timing = tempoIncasso(f);
        String dueDate = f.getDataScadenza() == null ? "—" : f.getDataScadenza().format(DF);
        String operationalStatus = StatoOperativo.etichetta(
                Fattura.PAGATA.equals(f.getStato()), f.getDataScadenza(), LocalDate.now());
        return new Object[]{f.numeroFormattato(), f.getData().format(DF), dueDate, issuedTime,
                f.getClienteDenominazione(), operationalStatus, timing, Ui.eur(f.totale())};
    }

    private static String tempoIncasso(Fattura fattura) {
        if (Fattura.PAGATA.equals(fattura.getStato())) {
            LocalDateTime paidAt = fattura.getPagataIl();
            if (paidAt == null) return "N/D storico";
            long days = ChronoUnit.DAYS.between(fattura.getData(), paidAt.toLocalDate());
            return "Incassata in " + Math.max(0, days) + " gg";
        }
        long days = ChronoUnit.DAYS.between(fattura.getData(), LocalDate.now());
        return days < 0 ? "Data futura" : "Da incassare: " + days + " gg";
    }

    @Override
    protected void onAdd() {
        if (com.pmi.fatture.db.ClienteDao.findAll().isEmpty()) {
            Ui.info(this, "Creare prima almeno un cliente dalla sezione Clienti.");
            return;
        }
        FatturaEditorDialog d = new FatturaEditorDialog(SwingUtilities.getWindowAncestor(this));
        d.setVisible(true);
        if (d.isSaved()) {
            Ui.info(this, "Fattura " + d.getFattura().numeroFormattato() + " emessa con successo.");
            refresh();
        }
    }

    @Override
    protected void onEdit(Fattura f) {
        Ui.info(this, "Le fatture emesse non sono modificabili. Usare Anteprima/Stampa per ristamparle.");
    }

    @Override
    protected void onDelete(Fattura f) {
        if (Ui.conferma(this, "Eliminare la fattura " + f.numeroFormattato() + "? L'operazione non è reversibile.")) {
            FatturaDao.elimina(f.getId());
            refresh();
        }
    }

    private void duplicaSelezionata() {
        Fattura selected = selectedItem();
        if (selected == null) {
            Ui.info(this, "Selezionare prima una fattura dalla tabella.");
            return;
        }
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                Fattura source = FatturaDao.findById(selected.getId());
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    if (source == null) {
                        Ui.error(this, "La fattura selezionata non esiste più.");
                        return;
                    }
                    FatturaEditorDialog dialog = new FatturaEditorDialog(
                            SwingUtilities.getWindowAncestor(this), source);
                    dialog.setVisible(true);
                    if (dialog.isSaved()) {
                        Ui.info(this, "Fattura " + dialog.getFattura().numeroFormattato() + " emessa come copia.");
                        refresh();
                    }
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    Ui.error(this, "Impossibile duplicare la fattura: " + ex.getMessage());
                });
            }
        });
    }

    private void inviaEmail() {
        Fattura selected = selectedItem();
        if (selected == null) {
            Ui.info(this, "Selezionare prima una fattura dalla tabella.");
            return;
        }
        String destinatario = selected.getClienteEmail();
        if (destinatario == null || destinatario.isBlank()) {
            Ui.error(this, "Il cliente \"" + selected.getClienteDenominazione()
                    + "\" non ha un indirizzo email nel database. Aggiungilo alla scheda cliente e riprova.");
            return;
        }

        MailService.SmtpConfig config;
        try {
            config = smtpConfig();
        } catch (IllegalArgumentException ex) {
            Ui.error(this, ex.getMessage() + "\nConfigura il server SMTP in Impostazioni.");
            return;
        }

        if (!Ui.conferma(this, "Inviare la fattura " + selected.numeroFormattato()
                + " in PDF a " + destinatario + "?")) return;

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                Fattura fattura = FatturaDao.findById(selected.getId());
                if (fattura == null) {
                    throw new IllegalStateException("La fattura selezionata non esiste più.");
                }
                MailService.inviaFattura(config, fattura, destinatario);
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    Ui.info(FatturePanel.this, "Fattura inviata a " + destinatario + ".");
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    Ui.error(FatturePanel.this, "Invio email non riuscito: "
                            + (ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()));
                });
            }
        });
    }

    private static MailService.SmtpConfig smtpConfig() {
        int port;
        try {
            port = Integer.parseInt(AppConfig.get("smtp.port", "587"));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("La porta SMTP configurata non è valida.");
        }
        MailService.Security security;
        try {
            security = MailService.Security.valueOf(AppConfig.get("smtp.security", "STARTTLS"));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("La modalità di sicurezza SMTP configurata non è valida.");
        }
        return new MailService.SmtpConfig(
                AppConfig.get("smtp.host", ""),
                port,
                AppConfig.get("smtp.username", ""),
                AppConfig.get("smtp.password", ""),
                AppConfig.get("smtp.sender", ""),
                security);
    }

    private void esportaPdf(Fattura f) {
        JFileChooser fc = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
        fc.setSelectedFile(new java.io.File(f.numeroFormattato() + ".pdf"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path dest = fc.getSelectedFile().toPath();
        runExport("PDF esportato in:\n" + dest, () -> {
            Fattura detailed = FatturaDao.findById(f.getId());
            if (detailed == null) throw new IllegalStateException("La fattura selezionata non esiste più.");
            PdfExporter.esporta(detailed, dest);
        }, () -> {
            if (Ui.conferma(this, "Aprire il file PDF appena creato?")) {
                AppExecutors.virtualExecutor().submit(() -> {
                    try {
                        Desktop.getDesktop().open(dest.toFile());
                    } catch (Exception ex) {
                        SwingUtilities.invokeLater(() -> Ui.error(this,
                                "Impossibile aprire il PDF: " + ex.getMessage()));
                    }
                });
            }
        });
    }

    private void esportaExcel(Fattura f) {
        var percorso = SpreadsheetExportDialog.scegliPercorso(this, f.numeroFormattato());
        if (percorso.isEmpty()) return;
        Path destination = percorso.get();
        runExport("File Excel esportato in:\n" + destination.toAbsolutePath(), () -> {
            Fattura detailed = FatturaDao.findById(f.getId());
            if (detailed == null) throw new IllegalStateException("La fattura selezionata non esiste più.");
            ExcelExporter.esporta(detailed, destination);
        }, () -> { });
    }

    private void runExport(String successMessage, Runnable export, Runnable onSuccess) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                export.run();
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    Ui.info(this, successMessage);
                    onSuccess.run();
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    Ui.error(this, ex.getMessage() == null
                            ? "Esportazione non riuscita." : ex.getMessage());
                });
            }
        });
    }

    private void loadDetailedInvoice(long invoiceId,
                                     java.util.function.BiConsumer<Fattura, String> loaded) {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                Fattura invoice = FatturaDao.findById(invoiceId);
                String html = invoice == null ? null : InvoiceHtml.of(invoice);
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    if (invoice == null) {
                        Ui.error(this, "La fattura selezionata non esiste più.");
                    } else {
                        loaded.accept(invoice, html);
                    }
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    setCursor(Cursor.getDefaultCursor());
                    Ui.error(this, "Impossibile caricare la fattura: " + ex.getMessage());
                });
            }
        });
    }
}
