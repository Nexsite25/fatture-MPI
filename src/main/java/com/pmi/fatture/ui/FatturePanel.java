package com.pmi.fatture.ui;

import com.pmi.fatture.db.FatturaDao;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.service.FatturaService;
import com.pmi.fatture.service.MailService;
import com.pmi.fatture.service.PdfExporter;
import com.pmi.fatture.service.ExcelExporter;
import com.pmi.fatture.service.fe.FatturaPaExporter;
import com.pmi.fatture.config.AppConfig;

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
            new JComboBox<>(new String[]{"Tutte", "Emesse / non pagate", "Pagate"});
    private final JComboBox<String> sortFilter = new JComboBox<>(new String[]{
            "Data emissione: recenti", "Data emissione: meno recenti", "Importo: crescente",
            "Importo: decrescente", "Priorità incasso"
    });
    private LocalDate appliedDateFrom;
    private LocalDate appliedDateTo;
    private LocalTime appliedTimeFrom;
    private LocalTime appliedTimeTo;

    public FatturePanel() {
        super("Fatture", new String[]{
                "Numero", "Data fattura", "Scadenza", "Ora emissione", "Cliente", "Stato", "FE", "Tempistica", "Totale"
        });
        configureFilters();
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    Fattura f = selezionata();
                    if (f != null) {
                        new FatturaViewDialog(SwingUtilities.getWindowAncestor(FatturePanel.this), f)
                                .setVisible(true);
                    }
                }
            }
        });
    }

    @Override
    protected void addExtraButtons(JToolBar bar) {
        JButton bAnteprima = new JButton("Anteprima / Stampa", Ui.icon(Ui.IconName.PRINT, Ui.TEXT, 15));
        JButton bPdf = new JButton("Esporta PDF", Ui.icon(Ui.IconName.PDF, Ui.TEXT, 15));
        JButton bExcel = new JButton("Esporta Excel");
        JButton bXml = new JButton("Esporta FatturaPA");
        JButton bFe = new JButton("Stato FE…");
        JButton bEmail = new JButton("Invia email", Ui.icon(Ui.IconName.EMAIL, Ui.TEXT, 15));
        JButton bPaga = new JButton("Segna pagata", Ui.icon(Ui.IconName.CHECK, new Color(31, 142, 99), 15));
        Ui.styleSecondary(bAnteprima);
        Ui.styleSecondary(bPdf);
        Ui.styleSecondary(bExcel);
        Ui.styleSecondary(bXml);
        Ui.styleSecondary(bFe);
        Ui.styleSecondary(bEmail);
        Ui.styleSecondary(bPaga);
        bar.add(bAnteprima);
        bar.add(bPdf);
        bar.add(bExcel);
        bar.add(bXml);
        bar.add(bFe);
        bar.add(bEmail);
        bar.add(bPaga);

        bAnteprima.addActionListener(e -> {
            Fattura f = selezionata();
            if (f != null) new FatturaViewDialog(SwingUtilities.getWindowAncestor(this), f).setVisible(true);
        });
        bPdf.addActionListener(e -> {
            Fattura f = selezionata();
            if (f != null) esportaPdf(f);
        });
        bExcel.addActionListener(e -> {
            Fattura f = selezionata();
            if (f != null) esportaExcel(f);
        });
        bXml.addActionListener(e -> esportaFatturaPa());
        bFe.addActionListener(e -> aggiornaStatoFe());
        bEmail.addActionListener(e -> inviaEmail());
        bPaga.addActionListener(e -> {
            Fattura f = selezionata();
            if (f == null) return;
            boolean pagare = !Fattura.PAGATA.equals(f.getStato());
            if (Ui.conferma(this, pagare
                    ? "Segnare la fattura " + f.numeroFormattato() + " come PAGATA?"
                    : "Riportare la fattura " + f.numeroFormattato() + " allo stato EMESSA?")) {
                FatturaService.segnaPagata(f.getId(), pagare);
                refresh();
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
        return FatturaDao.findAll(appliedDateFrom, appliedDateTo,
                appliedTimeFrom, appliedTimeTo, status, sortOrder);
    }

    @Override
    protected Object[] row(Fattura f) {
        String issuedTime = f.getEmessaIl() == null ? "N/D" : f.getEmessaIl().format(TIME_FORMAT);
        String timing = tempoIncasso(f);
        String dueDate = f.getDataScadenza() == null ? "—" : f.getDataScadenza().format(DF);
        return new Object[]{f.numeroFormattato(), f.getData().format(DF), dueDate, issuedTime,
                f.getClienteDenominazione(), f.getStato(), f.getStatoFe(), timing, Ui.eur(f.totale())};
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

    private Fattura selezionata() {
        Fattura f = selectedItem();
        if (f == null) {
            Ui.info(this, "Selezionare prima una fattura dalla tabella.");
            return null;
        }
        return FatturaDao.findById(f.getId());
    }

    private void inviaEmail() {
        Fattura fattura = selezionata();
        if (fattura == null) return;
        String destinatario = fattura.getClienteEmail();
        if (destinatario == null || destinatario.isBlank()) {
            Ui.error(this, "Il cliente \"" + fattura.getClienteDenominazione()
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

        if (!Ui.conferma(this, "Inviare la fattura " + fattura.numeroFormattato()
                + " in PDF a " + destinatario + "?")) return;

        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            @Override
            protected Void doInBackground() throws Exception {
                MailService.inviaFattura(config, fattura, destinatario);
                return null;
            }

            @Override
            protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    get();
                    Ui.info(FatturePanel.this, "Fattura inviata a " + destinatario + ".");
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    Ui.error(FatturePanel.this, "Invio email non riuscito: "
                            + (cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage()));
                }
            }
        };
        worker.execute();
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
        try {
            PdfExporter.esporta(f, dest);
            Ui.info(this, "PDF esportato in:\n" + dest);
            if (Ui.conferma(this, "Aprire il file PDF appena creato?")) {
                Desktop.getDesktop().open(dest.toFile());
            }
        } catch (Exception ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void esportaExcel(Fattura f) {
        var percorso = SpreadsheetExportDialog.scegliPercorso(this, f.numeroFormattato());
        if (percorso.isEmpty()) return;
        try {
            ExcelExporter.esporta(f, percorso.get());
            Ui.info(this, "File Excel esportato in:\n" + percorso.get().toAbsolutePath());
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void esportaFatturaPa() {
        Fattura f = selezionata();
        if (f == null) return;
        JFileChooser fc = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
        fc.setSelectedFile(new java.io.File(f.numeroFormattato() + "-fatturapa.xml"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            FatturaPaExporter.ExportResult result = FatturaService.esportaFatturaPa(f.getId(), fc.getSelectedFile().toPath());
            Ui.info(this, "XML FatturaPA esportato in:\n" + result.path()
                    + "\nProgressivo invio: " + result.progressivo());
            refresh();
        } catch (Exception ex) {
            Ui.error(this, ex.getMessage() == null ? ex.toString() : ex.getMessage());
        }
    }

    private void aggiornaStatoFe() {
        Fattura f = selezionata();
        if (f == null) return;
        String[] opzioni = {Fattura.FE_BOZZA, Fattura.FE_PRONTA, Fattura.FE_INVIATA,
                Fattura.FE_ACCETTATA, Fattura.FE_RIFIUTATA};
        String scelta = (String) JOptionPane.showInputDialog(this,
                "Stato FE attuale: " + f.getStatoFe()
                        + "\nSelezionare il nuovo stato (senza invio SDI automatico):",
                "Stato fatturazione elettronica",
                JOptionPane.QUESTION_MESSAGE, null, opzioni, f.getStatoFe());
        if (scelta == null || scelta.equals(f.getStatoFe())) return;
        String messaggio = "";
        if (Fattura.FE_RIFIUTATA.equals(scelta)) {
            messaggio = JOptionPane.showInputDialog(this, "Motivo del rifiuto (opzionale):", f.getFeMessaggio());
            if (messaggio == null) return;
        }
        try {
            FatturaService.aggiornaStatoFe(f.getId(), scelta, messaggio);
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }
}
