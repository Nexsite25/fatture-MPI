package com.pmi.fatture.ui;

import com.pmi.fatture.db.FatturaFornitoreDao;
import com.pmi.fatture.model.FatturaFornitore;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

public final class AcquistiPanel extends JPanel {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Fornitore", "Numero", "Data", "Tipo", "Previsto", "Totale",
                    "Ordine di lavoro", "Metodo pagamento", "Scadenza", "Data pagamento",
                    "Ordine fatturazione", "Stato pagamento"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JTextField search = new JTextField(20);
    private final JComboBox<String> status = new JComboBox<>(
            new String[]{"Tutte", "Da pagare", "In scadenza", "Scadute", "Pagate"});
    private final JComboBox<String> purchaseType = new JComboBox<>(
            new String[]{"Tutti i tipi", "Previsti", "Ordini di lavoro", "Fatture effettive"});
    private final JComboBox<String> billingStatus = new JComboBox<>(
            new String[]{"Tutti gli stati fatturazione", "Da fatturare",
                    "Fatturato parziale", "Fatturato"});
    private List<FatturaFornitore> invoices = List.of();
    private List<FatturaFornitore> visibleInvoices = List.of();
    private final AtomicLong refreshGeneration = new AtomicLong();

    public AcquistiPanel() {
        setLayout(new BorderLayout(0, 10));
        setBackground(Ui.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(16, 20, 20, 20));

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        JButton refresh = new JButton("Aggiorna");
        JButton create = new JButton("Nuova fattura");
        JButton edit = new JButton("Modifica fattura / righe");
        JButton payment = new JButton("Metodo / scadenza");
        JButton paid = new JButton("Segna pagata");
        JButton reopen = new JButton("Riapri pagamento");
        Ui.styleSecondary(refresh);
        Ui.stylePrimary(create);
        Ui.styleSecondary(edit);
        Ui.styleSecondary(payment);
        Ui.styleSecondary(paid);
        Ui.styleSecondary(reopen);
        toolbar.add(new JLabel("Cerca"));
        Ui.styleSearch(search);
        toolbar.add(search);
        toolbar.add(status);
        toolbar.add(refresh);
        toolbar.add(create);
        toolbar.add(edit);
        toolbar.add(payment);
        toolbar.add(paid);
        toolbar.add(reopen);
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filters.setOpaque(false);
        filters.add(new JLabel("Tipo acquisto"));
        filters.add(purchaseType);
        filters.add(new JLabel("Stato fatturazione"));
        filters.add(billingStatus);
        JPanel controls = new JPanel(new BorderLayout(0, 8));
        controls.setOpaque(false);
        controls.add(toolbar, BorderLayout.NORTH);
        controls.add(filters, BorderLayout.SOUTH);
        add(controls, BorderLayout.NORTH);

        Ui.styleTable(table);
        table.setAutoCreateRowSorter(true);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        int[] widths = {150, 90, 90, 125, 100, 100, 145, 130, 95, 105, 135, 125};
        for (int column = 0; column < widths.length; column++) {
            table.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
        }
        JScrollPane tableScroll = new JScrollPane(table);
        Ui.styleScroll(tableScroll);
        ResponsiveTableSupport.configure(table, tableScroll,
                widths, new int[]{110, 75, 80, 90, 75, 85, 100, 95, 85, 90, 100, 95});
        add(tableScroll, BorderLayout.CENTER);

        refresh.addActionListener(e -> refresh());
        create.addActionListener(e -> {
            FatturaFornitore saved = FatturaFornitoreEditorDialog.apri(
                    SwingUtilities.getWindowAncestor(this), 0, null);
            if (saved != null) refresh();
        });
        edit.addActionListener(e -> modificaFattura());
        search.addActionListener(e -> aggiornaTabella());
        search.getDocument().addDocumentListener((SimpleDocumentListener) event -> aggiornaTabella());
        status.addActionListener(e -> aggiornaTabella());
        purchaseType.addActionListener(e -> aggiornaTabella());
        billingStatus.addActionListener(e -> aggiornaTabella());
        payment.addActionListener(e -> {
            FatturaFornitore invoice = selezionata();
            if (invoice != null) CollegamentoFatturaDialog.aggiornaPagamento(this, invoice, this::refresh);
        });
        paid.addActionListener(e -> aggiornaStatoPagamento(true));
        reopen.addActionListener(e -> aggiornaStatoPagamento(false));
        JPopupMenu menu = new JPopupMenu();
        JMenuItem payItem = new JMenuItem("Segna pagata");
        JMenuItem reopenItem = new JMenuItem("Riapri pagamento");
        menu.add(payItem);
        menu.add(reopenItem);
        payItem.addActionListener(e -> aggiornaStatoPagamento(true));
        reopenItem.addActionListener(e -> aggiornaStatoPagamento(false));
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            private void selectRow(java.awt.event.MouseEvent event) {
                int row = table.rowAtPoint(event.getPoint());
                if (row >= 0) table.setRowSelectionInterval(row, row);
            }
            @Override public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2) modificaFattura();
            }
            @Override public void mousePressed(java.awt.event.MouseEvent event) {
                if (event.isPopupTrigger()) selectRow(event);
            }
            @Override public void mouseReleased(java.awt.event.MouseEvent event) {
                if (event.isPopupTrigger()) {
                    selectRow(event);
                    if (table.getSelectedRow() >= 0) menu.show(table, event.getX(), event.getY());
                }
            }
        });
        int shortcut = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_N, shortcut), "nuovo");
        getActionMap().put("nuovo", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { create.doClick(); }
        });
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_F, shortcut), "cerca");
        getActionMap().put("cerca", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { search.requestFocusInWindow(); }
        });
        table.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "apri");
        table.getActionMap().put("apri", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { modificaFattura(); }
        });
    }

    public void refresh() {
        long generation = refreshGeneration.incrementAndGet();
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                List<FatturaFornitore> loaded = FatturaFornitoreDao.findAll();
                SwingUtilities.invokeLater(() -> {
                    if (generation != refreshGeneration.get()) return;
                    invoices = loaded;
                    aggiornaTabella();
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    if (generation == refreshGeneration.get()) {
                        Ui.error(this, "Impossibile caricare le fatture fornitore: " + ex.getMessage());
                    }
                });
            }
        });
    }

    private void aggiornaTabella() {
        model.setRowCount(0);
        String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        String selectedStatus = (String) status.getSelectedItem();
        String selectedType = (String) purchaseType.getSelectedItem();
        String selectedBillingStatus = (String) billingStatus.getSelectedItem();
        LocalDate today = LocalDate.now();
        List<FatturaFornitore> visible = new ArrayList<>();
        for (FatturaFornitore invoice : invoices) {
            boolean matchesSearch = query.isEmpty()
                    || invoice.fornitore().toLowerCase(java.util.Locale.ROOT).contains(query)
                    || invoice.numero().toLowerCase(java.util.Locale.ROOT).contains(query)
                    || invoice.riferimentoOrdineLavoro().toLowerCase(java.util.Locale.ROOT).contains(query);
            boolean matchesStatus = switch (selectedStatus == null ? "Tutte" : selectedStatus) {
                case "Da pagare" -> !invoice.pagata();
                case "In scadenza" -> "In scadenza".equals(StatoOperativo.etichetta(
                        invoice.pagata(), invoice.dataScadenza(), today));
                case "Scadute" -> "Scaduta".equals(StatoOperativo.etichetta(
                        invoice.pagata(), invoice.dataScadenza(), today));
                case "Pagate" -> invoice.pagata();
                default -> true;
            };
            boolean matchesType = switch (selectedType == null ? "Tutti i tipi" : selectedType) {
                case "Previsti" -> "PREVISTO".equals(invoice.tipoAcquisto());
                case "Ordini di lavoro" -> "ORDINE_LAVORO".equals(invoice.tipoAcquisto());
                case "Fatture effettive" -> "FATTURA_EFFETTIVA".equals(invoice.tipoAcquisto());
                default -> true;
            };
            boolean matchesBillingStatus = switch (
                    selectedBillingStatus == null ? "Tutti gli stati fatturazione" : selectedBillingStatus) {
                case "Da fatturare" -> "DA_FATTURARE".equals(invoice.statoFatturazione());
                case "Fatturato parziale" -> "FATTURATO_PARZIALE".equals(invoice.statoFatturazione());
                case "Fatturato" -> "FATTURATO".equals(invoice.statoFatturazione());
                default -> true;
            };
            if (matchesSearch && matchesStatus && matchesType && matchesBillingStatus) visible.add(invoice);
        }
        for (FatturaFornitore invoice : visible) {
            model.addRow(new Object[]{
                    invoice.fornitore(), invoice.numero(), format(invoice.data()),
                    tipoLabel(invoice.tipoAcquisto()),
                    invoice.importoPrevisto() == null ? "" : Ui.eur(invoice.importoPrevisto()),
                    Ui.eur(invoice.totale()), invoice.riferimentoOrdineLavoro(),
                    invoice.metodoPagamentoDettaglio().isBlank()
                            ? invoice.metodoPagamento() : invoice.metodoPagamentoDettaglio(),
                    format(invoice.dataScadenza()),
                    format(invoice.dataEffettivaPagamento() == null
                            ? invoice.pagataIl() : invoice.dataEffettivaPagamento()),
                    statoFatturazioneLabel(invoice.statoFatturazione()),
                    StatoOperativo.etichetta(invoice.pagata(), invoice.dataScadenza(), today)
            });
        }
        visibleInvoices = List.copyOf(visible);
    }

    private FatturaFornitore selezionata() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Ui.info(this, "Selezionare una fattura fornitore.");
            return null;
        }
        int modelRow = table.convertRowIndexToModel(row);
        return visibleInvoices.get(modelRow);
    }

    private void aggiornaStatoPagamento(boolean pagata) {
        FatturaFornitore invoice = selezionata();
        if (invoice == null) return;
        if (invoice.pagata() == pagata) {
            Ui.info(this, pagata ? "La fattura risulta già pagata." : "La fattura risulta già da pagare.");
            return;
        }

        String action = pagata ? "registrare il pagamento di " : "riaprire ";
        if (!Ui.conferma(this, "Confermare di " + action + "la fattura " + invoice.numero() + "?")) return;
        try {
            FatturaFornitoreDao.segnaPagata(invoice.id(), pagata);
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile aggiornare il pagamento: " + ex.getMessage());
        }
    }

    private void modificaFattura() {
        FatturaFornitore invoice = selezionata();
        if (invoice == null) return;
        FatturaFornitore saved = FatturaFornitoreEditorDialog.apri(
                SwingUtilities.getWindowAncestor(this), invoice.fornitoreId(), invoice);
        if (saved != null) refresh();
    }

    private static String format(LocalDate date) {
        return date == null ? "" : date.format(DATE_FORMAT);
    }

    private static String tipoLabel(String type) {
        return switch (type) {
            case "PREVISTO" -> "Previsto";
            case "ORDINE_LAVORO" -> "Ordine di lavoro";
            default -> "Fattura effettiva";
        };
    }

    private static String statoFatturazioneLabel(String state) {
        return switch (state) {
            case "DA_FATTURARE" -> "Da fatturare";
            case "FATTURATO_PARZIALE" -> "Fatturato parziale";
            default -> "Fatturato";
        };
    }

    @FunctionalInterface
    private interface SimpleDocumentListener extends javax.swing.event.DocumentListener {
        void changed(javax.swing.event.DocumentEvent event);
        @Override default void insertUpdate(javax.swing.event.DocumentEvent e) { changed(e); }
        @Override default void removeUpdate(javax.swing.event.DocumentEvent e) { changed(e); }
        @Override default void changedUpdate(javax.swing.event.DocumentEvent e) { changed(e); }
    }
}
