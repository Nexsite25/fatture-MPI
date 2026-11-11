package com.pmi.fatture.ui;

import com.pmi.fatture.db.FatturaFornitoreDao;
import com.pmi.fatture.db.FornitoreDao;
import com.pmi.fatture.model.FatturaFornitore;
import com.pmi.fatture.model.Fornitore;
import com.pmi.fatture.model.NaturaIva;
import com.pmi.fatture.model.RigaFatturaFornitore;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;

final class FatturaFornitoreEditorDialog extends JDialog {
    private static final String[] PAYMENT_METHODS = {
            "", "RiBa 30 giorni", "RiBa 60 giorni", "RiBa 90 giorni",
            "Bonifico", "Acconto", "Alla consegna", "Al ritiro"
    };
    private static final Choice[] PURCHASE_TYPES = {
            new Choice("FATTURA_EFFETTIVA", "Fattura effettiva"),
            new Choice("PREVISTO", "Costo previsto"),
            new Choice("ORDINE_LAVORO", "Ordine di lavoro")
    };
    private static final Choice[] BILLING_STATUSES = {
            new Choice("DA_FATTURARE", "Da fatturare"),
            new Choice("FATTURATO_PARZIALE", "Fatturato parzialmente"),
            new Choice("FATTURATO", "Fatturato")
    };

    private final long supplierId;
    private final String supplierName;
    private final FatturaFornitore existing;
    private final JTextField number = new JTextField(18);
    private final JTextField date = new JTextField(LocalDate.now().toString(), 12);
    private final JComboBox<String> paymentMethod = new JComboBox<>(PAYMENT_METHODS);
    private final DateInput dueDate = new DateInput();
    private final DateInput paidDate = new DateInput();
    private final JComboBox<Choice> purchaseType = new JComboBox<>(PURCHASE_TYPES);
    private final JTextField expectedAmount = new JTextField(12);
    private final JTextField workOrder = new JTextField(18);
    private final JComboBox<Choice> billingStatus = new JComboBox<>(BILLING_STATUSES);
    private final JTextField notes = new JTextField(22);
    private final List<RigaFatturaFornitore> lines = new ArrayList<>();
    private final DefaultTableModel lineModel = new DefaultTableModel(new String[]{
            "Descrizione", "Quantità", "Prezzo unitario", "Sconto %", "Aliquota", "Natura IVA",
            "Imponibile", "IVA", "Totale"
    }, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable lineTable = new JTable(lineModel);
    private final JLabel totals = new JLabel();
    private FatturaFornitore result;

    static FatturaFornitore apri(Window owner, long supplierId, FatturaFornitore invoice) {
        Fornitore supplier;
        if (invoice != null) {
            FatturaFornitore loaded = FatturaFornitoreDao.findById(invoice.id());
            if (loaded == null) {
                Ui.error(owner, "Fattura fornitore non trovata.");
                return null;
            }
            invoice = loaded;
            FatturaFornitore selectedInvoice = invoice;
            supplier = FornitoreDao.findAll().stream()
                    .filter(item -> item.id() == selectedInvoice.fornitoreId()).findFirst().orElse(null);
        } else if (supplierId > 0) {
            supplier = FornitoreDao.findAll().stream()
                    .filter(item -> item.id() == supplierId).findFirst().orElse(null);
        } else {
            supplier = scegliFornitore(owner);
        }
        if (supplier == null) {
            if (supplierId > 0 || invoice != null) Ui.error(owner, "Fornitore non trovato.");
            return null;
        }
        FatturaFornitoreEditorDialog dialog =
                new FatturaFornitoreEditorDialog(owner, supplier, invoice);
        dialog.setVisible(true);
        return dialog.result;
    }

    private FatturaFornitoreEditorDialog(Window owner, Fornitore supplier, FatturaFornitore invoice) {
        super(owner, invoice == null ? "Registra fattura fornitore" : "Modifica fattura fornitore",
                ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        supplierId = supplier.id();
        supplierName = supplier.ragioneSociale();
        existing = invoice;
        paymentMethod.setEditable(true);
        if (invoice != null) {
            number.setText(invoice.numero());
            date.setText(invoice.data().toString());
            paymentMethod.setSelectedItem(invoice.metodoPagamento());
            dueDate.setValue(invoice.dataScadenza());
            paidDate.setValue(invoice.dataEffettivaPagamento());
            selectChoice(purchaseType, invoice.tipoAcquisto());
            expectedAmount.setText(invoice.importoPrevisto() == null ? ""
                    : invoice.importoPrevisto().toPlainString());
            workOrder.setText(invoice.riferimentoOrdineLavoro());
            selectChoice(billingStatus, invoice.statoFatturazione());
            notes.setText(invoice.note());
            lines.addAll(invoice.righe());
        }

        JPanel header = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, header, 0, "Fornitore", new JLabel(supplierName));
        Ui.rigaForm(gbc, header, 1, "Numero fattura *", number);
        Ui.rigaForm(gbc, header, 2, "Data (aaaa-mm-gg) *", date);
        Ui.rigaForm(gbc, header, 3, "Metodo di pagamento", paymentMethod);
        Ui.rigaForm(gbc, header, 4, "Scadenza (aaaa-mm-gg)", dueDate);
        Ui.rigaForm(gbc, header, 5, "Data pagamento (aaaa-mm-gg)", paidDate);
        Ui.rigaForm(gbc, header, 6, "Tipo acquisto", purchaseType);
        Ui.rigaForm(gbc, header, 7, "Importo previsto (€)", expectedAmount);
        Ui.rigaForm(gbc, header, 8, "Ordine di lavoro / commessa", workOrder);
        Ui.rigaForm(gbc, header, 9, "Stato fatturazione", billingStatus);
        Ui.rigaForm(gbc, header, 10, "Note", notes);

        Ui.styleTable(lineTable);
        JPanel lineControls = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JButton addLine = new JButton("Aggiungi riga");
        JButton editLine = new JButton("Modifica riga");
        JButton removeLine = new JButton("Rimuovi riga");
        Ui.styleSecondary(addLine);
        Ui.styleSecondary(editLine);
        Ui.styleSecondary(removeLine);
        lineControls.add(addLine);
        lineControls.add(editLine);
        lineControls.add(removeLine);
        JPanel linesPanel = new JPanel(new BorderLayout(0, 6));
        linesPanel.add(lineControls, BorderLayout.NORTH);
        JScrollPane lineScroll = new JScrollPane(lineTable);
        Ui.styleScroll(lineScroll);
        linesPanel.add(lineScroll, BorderLayout.CENTER);
        JPanel lineFooter = new JPanel(new BorderLayout());
        if (invoice != null && invoice.righe().isEmpty()) {
            JLabel historical = new JLabel("Fattura storica senza righe: non viene stimata alcuna ripartizione IVA.");
            historical.setForeground(Ui.MUTED);
            lineFooter.add(historical, BorderLayout.WEST);
        }
        lineFooter.add(totals, BorderLayout.EAST);
        linesPanel.add(lineFooter, BorderLayout.SOUTH);

        JButton save = new JButton("Salva fattura");
        JButton cancel = new JButton("Annulla");
        Ui.stylePrimary(save);
        Ui.styleSecondary(cancel);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(cancel);
        actions.add(save);
        cancel.addActionListener(event -> dispose());
        save.addActionListener(event -> salva());
        addLine.addActionListener(event -> modificaRiga(null, -1));
        editLine.addActionListener(event -> {
            int index = lineTable.getSelectedRow();
            if (index >= 0) modificaRiga(lines.get(lineTable.convertRowIndexToModel(index)), lineTable.convertRowIndexToModel(index));
            else Ui.info(this, "Selezionare una riga.");
        });
        removeLine.addActionListener(event -> {
            int index = lineTable.getSelectedRow();
            if (index < 0) {
                Ui.info(this, "Selezionare una riga.");
                return;
            }
            lines.remove(lineTable.convertRowIndexToModel(index));
            aggiornaRighe();
        });
        lineTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2) {
                    int index = lineTable.convertRowIndexToModel(lineTable.getSelectedRow());
                    if (index >= 0) modificaRiga(lines.get(index), index);
                }
            }
        });

        add(header, BorderLayout.NORTH);
        add(linesPanel, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        aggiornaRighe();
        setSize(1020, 690);
        setLocationRelativeTo(owner);
    }

    private static Fornitore scegliFornitore(Window owner) {
        List<Fornitore> suppliers = FornitoreDao.findAll();
        if (suppliers.isEmpty()) {
            Ui.info(owner, "Registrare prima almeno un fornitore.");
            return null;
        }
        JComboBox<Fornitore> choices = new JComboBox<>(suppliers.toArray(Fornitore[]::new));
        choices.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                     boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof Fornitore supplier) setText(supplier.ragioneSociale());
                return this;
            }
        });
        if (JOptionPane.showConfirmDialog(owner, choices, "Seleziona fornitore",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return null;
        return (Fornitore) choices.getSelectedItem();
    }

    private void modificaRiga(RigaFatturaFornitore current, int index) {
        JTextField description = new JTextField(current == null ? "" : current.descrizione(), 22);
        JTextField quantity = new JTextField(current == null ? "1" : current.quantita().toPlainString(), 10);
        JTextField price = new JTextField(current == null ? "0,00" : current.prezzoUnitario().toPlainString(), 10);
        JTextField discount = new JTextField(current == null ? "0" : current.scontoPercentuale().toPlainString(), 10);
        JComboBox<IvaFields.Trattamento> rate = IvaFields.trattamento(
                current == null ? null : current.aliquotaIva(),
                current == null ? "" : current.naturaIva());
        JPanel form = new JPanel(new GridLayout(0, 2, 8, 6));
        form.add(new JLabel("Descrizione *")); form.add(description);
        form.add(new JLabel("Quantità *")); form.add(quantity);
        form.add(new JLabel("Prezzo unitario *")); form.add(price);
        form.add(new JLabel("Sconto %")); form.add(discount);
        form.add(new JLabel("Tipologia IVA")); form.add(rate);
        if (JOptionPane.showConfirmDialog(this, form, "Riga fattura fornitore",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            RigaFatturaFornitore row = new RigaFatturaFornitore(current == null ? 0 : current.id(), 0,
                    description.getText().trim(), Ui.bd(quantity.getText()), Ui.bd(price.getText()),
                    Ui.bd(discount.getText()), IvaFields.valoreAliquota(rate),
                    IvaFields.codiceNatura(rate));
            if (row.descrizione().isBlank() || row.descrizione().length() > 300
                    || row.quantita().signum() <= 0 || row.prezzoUnitario().signum() < 0
                    || row.scontoPercentuale().signum() < 0
                    || row.scontoPercentuale().compareTo(new BigDecimal("100")) > 0
                    || row.aliquotaIva().signum() < 0
                    || row.aliquotaIva().compareTo(new BigDecimal("100")) > 0) {
                throw new IllegalArgumentException("Verificare quantità, prezzo, sconto e IVA.");
            }
            NaturaIva.validaCoerenzaAliquota(row.aliquotaIva(), row.naturaIva());
            if (index < 0) lines.add(row); else lines.set(index, row);
            aggiornaRighe();
        } catch (RuntimeException ex) {
            Ui.error(this, "Dati riga non validi: " + ex.getMessage());
        }
    }

    private void aggiornaRighe() {
        lineModel.setRowCount(0);
        BigDecimal taxable = BigDecimal.ZERO;
        BigDecimal vat = BigDecimal.ZERO;
        for (RigaFatturaFornitore line : lines) {
            BigDecimal lineTaxable = line.imponibileRiga();
            BigDecimal lineVat = line.ivaRiga();
            taxable = taxable.add(lineTaxable);
            vat = vat.add(lineVat);
            lineModel.addRow(new Object[]{line.descrizione(), line.quantita(),
                    Ui.eur(line.prezzoUnitario()), line.scontoPercentuale(),
                    NaturaIva.etichettaAliquota(line.aliquotaIva(), line.naturaIva()),
                    NaturaIva.daCodice(line.naturaIva()).toString(), Ui.eur(lineTaxable),
                    Ui.eur(lineVat), Ui.eur(lineTaxable.add(lineVat))});
        }
        totals.setText("Imponibile: " + Ui.eur(taxable) + "   IVA: " + Ui.eur(vat)
                + "   Totale: " + Ui.eur(taxable.add(vat)));
    }

    private void salva() {
        try {
            String invoiceNumber = number.getText().trim();
            if (invoiceNumber.isBlank() || invoiceNumber.length() > 60) {
                throw new IllegalArgumentException("Numero fattura mancante o troppo lungo.");
            }
            LocalDate invoiceDate = LocalDate.parse(date.getText().trim());
            LocalDate due = dueDate.value();
            LocalDate paid = paidDate.value();
            if (due != null && due.isBefore(invoiceDate)) {
                throw new IllegalArgumentException("La scadenza non può precedere la data fattura.");
            }
            if (lines.isEmpty()) throw new IllegalArgumentException("Inserire almeno una riga.");
            String expectedText = expectedAmount.getText().trim().replace(',', '.');
            BigDecimal expected = expectedText.isEmpty() ? null : new BigDecimal(expectedText);
            Choice type = (Choice) purchaseType.getSelectedItem();
            Choice billing = (Choice) billingStatus.getSelectedItem();
            if (type == null || billing == null) throw new IllegalArgumentException("Selezionare tipo e stato.");
            String method = String.valueOf(paymentMethod.getSelectedItem()).trim();
            FatturaFornitore invoice = new FatturaFornitore(existing == null ? 0 : existing.id(),
                    supplierId, supplierName, invoiceNumber, invoiceDate, BigDecimal.ZERO,
                    notes.getText().trim(), method, due, paid, lines, type.value(), expected,
                    workOrder.getText().trim(), method, paid, billing.value());
            result = FatturaFornitoreDao.salva(invoice);
            dispose();
        } catch (RuntimeException ex) {
            Ui.error(this, "Dati fattura non validi: " + ex.getMessage());
        }
    }

    private static void selectChoice(JComboBox<Choice> combo, String value) {
        for (int i = 0; i < combo.getItemCount(); i++) {
            if (combo.getItemAt(i).value().equals(value)) {
                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    private record Choice(String value, String label) {
        @Override public String toString() { return label; }
    }

    private static final class DateInput extends JPanel {
        private final JCheckBox unset = new JCheckBox("Non impostata", true);
        private final JSpinner date = new JSpinner(new SpinnerDateModel());

        private DateInput() {
            super(new FlowLayout(FlowLayout.LEFT, 5, 0));
            date.setEditor(new JSpinner.DateEditor(date, "yyyy-MM-dd"));
            date.setEnabled(false);
            unset.addActionListener(event -> date.setEnabled(!unset.isSelected()));
            add(date);
            add(unset);
        }

        private void setValue(LocalDate value) {
            if (value == null) {
                unset.setSelected(true);
                date.setEnabled(false);
                return;
            }
            Date converted = Date.from(value.atStartOfDay(ZoneId.systemDefault()).toInstant());
            date.setValue(converted);
            unset.setSelected(false);
            date.setEnabled(true);
        }

        private LocalDate value() {
            if (unset.isSelected()) return null;
            return ((Date) date.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }
    }
}
