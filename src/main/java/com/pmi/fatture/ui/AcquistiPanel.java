package com.pmi.fatture.ui;

import com.pmi.fatture.model.FatturaFornitore;
import com.pmi.fatture.service.AcquistiService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class AcquistiPanel extends JPanel {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Fornitore", "Numero", "Data", "Totale", "Metodo", "Scadenza", "Stato"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JTextField search = new JTextField(20);
    private final JComboBox<String> status = new JComboBox<>(
            new String[]{"Tutte", "Da pagare", "Scadute", "Pagate"});
    private List<FatturaFornitore> invoices = List.of();
    private List<FatturaFornitore> visibleInvoices = List.of();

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
        toolbar.add(search);
        toolbar.add(status);
        toolbar.add(refresh);
        toolbar.add(create);
        toolbar.add(edit);
        toolbar.add(payment);
        toolbar.add(paid);
        toolbar.add(reopen);
        add(toolbar, BorderLayout.NORTH);

        table.setRowHeight(30);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.getTableHeader().setReorderingAllowed(false);
        table.setFillsViewportHeight(true);
        add(new JScrollPane(table), BorderLayout.CENTER);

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
        payment.addActionListener(e -> {
            FatturaFornitore invoice = selezionata();
            if (invoice != null) CollegamentoFatturaDialog.aggiornaPagamento(this, invoice, this::refresh);
        });
        paid.addActionListener(e -> aggiornaStatoPagamento(true));
        reopen.addActionListener(e -> aggiornaStatoPagamento(false));
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) {
                    modificaFattura();
                }
            }
        });
    }

    public void refresh() {
        try {
            invoices = AcquistiService.findAll();
            aggiornaTabella();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile caricare le fatture fornitore: " + ex.getMessage());
        }
    }

    private void aggiornaTabella() {
        model.setRowCount(0);
        String query = search.getText().trim().toLowerCase(java.util.Locale.ROOT);
        String selectedStatus = (String) status.getSelectedItem();
        LocalDate today = LocalDate.now();
        List<FatturaFornitore> visible = new ArrayList<>();
        for (FatturaFornitore invoice : invoices) {
            boolean matchesSearch = query.isEmpty()
                    || invoice.fornitore().toLowerCase(java.util.Locale.ROOT).contains(query)
                    || invoice.numero().toLowerCase(java.util.Locale.ROOT).contains(query);
            boolean matchesStatus = switch (selectedStatus == null ? "Tutte" : selectedStatus) {
                case "Da pagare" -> !invoice.pagata();
                case "Scadute" -> !invoice.pagata() && invoice.dataScadenza() != null
                        && invoice.dataScadenza().isBefore(today);
                case "Pagate" -> invoice.pagata();
                default -> true;
            };
            if (matchesSearch && matchesStatus) visible.add(invoice);
        }
        for (FatturaFornitore invoice : visible) {
            model.addRow(new Object[]{
                    invoice.fornitore(), invoice.numero(), format(invoice.data()), Ui.eur(invoice.totale()),
                    invoice.metodoPagamento(), format(invoice.dataScadenza()),
                    invoice.pagata() ? "Pagata il " + format(invoice.pagataIl()) : "Da pagare"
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
            AcquistiService.segnaPagata(invoice.id(), pagata);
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

    @FunctionalInterface
    private interface SimpleDocumentListener extends javax.swing.event.DocumentListener {
        void changed(javax.swing.event.DocumentEvent event);
        @Override default void insertUpdate(javax.swing.event.DocumentEvent e) { changed(e); }
        @Override default void removeUpdate(javax.swing.event.DocumentEvent e) { changed(e); }
        @Override default void changedUpdate(javax.swing.event.DocumentEvent e) { changed(e); }
    }
}
