package com.pmi.fatture.ui;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.db.DocumentoCommercialeDao;
import com.pmi.fatture.db.FornitoreDao;
import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.model.Fornitore;
import com.pmi.fatture.model.NaturaIva;
import com.pmi.fatture.model.RigaDocumentoCommerciale;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

final class DocumentoCommercialeEditorDialog extends JDialog {
    private static final String[] STATI = {"BOZZA", "INVIATO", "CONFERMATO", "PARZIALE", "EVASO", "ANNULLATO"};
    private final DocumentoCommerciale.Categoria categoria;
    private final DocumentoCommerciale.Tipo tipo;
    private final DocumentoCommerciale originale;
    private final JComboBox<Object> controparte = new JComboBox<>();
    private final JTextField data = new JTextField(LocalDate.now().toString(), 11);
    private final JTextField consegna = new JTextField(11);
    private final JTextField validoFinoAl = new JTextField(11);
    private final JTextField serie = new JTextField(8);
    private final JTextField oggetto = new JTextField(24);
    private final JTextField riferimento = new JTextField(24);
    private final JTextField note = new JTextField(28);
    private final JComboBox<String> stato = new JComboBox<>(STATI);
    private final JCheckBox evaso = new JCheckBox("Evaso");
    private final JLabel numero = new JLabel();
    private final DefaultTableModel lineModel = new DefaultTableModel(
            new String[]{"Descrizione", "Q.tà", "Prezzo", "Sconto %", "IVA %", "Natura IVA"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(lineModel);
    private final List<RigaDocumentoCommerciale> lines = new ArrayList<>();
    private DocumentoCommerciale result;

    DocumentoCommercialeEditorDialog(Window owner, DocumentoCommerciale.Categoria categoria,
                                     DocumentoCommerciale.Tipo tipo, DocumentoCommerciale base,
                                     boolean duplicate) {
        super(owner, title(categoria, tipo, base, duplicate), ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        this.categoria = categoria;
        this.tipo = tipo;
        this.originale = duplicate ? null : base;
        inizializzaControparti();
        if (base != null) {
            data.setText(base.getData().toString());
            consegna.setText(base.getConsegna() == null ? "" : base.getConsegna().toString());
            validoFinoAl.setText(base.getValidoFinoAl() == null ? "" : base.getValidoFinoAl().toString());
            serie.setText(base.getSerie());
            oggetto.setText(base.getOggetto());
            riferimento.setText(base.getRiferimento());
            note.setText(base.getNote());
            stato.setSelectedItem(base.getStato());
            evaso.setSelected(base.isEvaso());
            selezionaControparte(base.getControparteId());
            base.getRighe().forEach(r -> lines.add(duplicate ? r.senzaId() : r));
        }
        aggiornaNumero();
        aggiornaTabella();

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        int row = 0;
        Ui.rigaForm(gbc, form, row++, tipo == DocumentoCommerciale.Tipo.VENDITA ? "Cliente *" : "Fornitore *", controparte);
        Ui.rigaForm(gbc, form, row++, "Data (aaaa-mm-gg) *", data);
        Ui.rigaForm(gbc, form, row++, "Consegna prevista", consegna);
        if (categoria == DocumentoCommerciale.Categoria.PREVENTIVO
                && tipo == DocumentoCommerciale.Tipo.VENDITA) {
            Ui.rigaForm(gbc, form, row++, "Valido fino al (aaaa-mm-gg)", validoFinoAl);
        }
        Ui.rigaForm(gbc, form, row++, "Serie / numero", numeroPanel());
        Ui.rigaForm(gbc, form, row++, "Oggetto", oggetto);
        Ui.rigaForm(gbc, form, row++, "Riferimento", riferimento);
        Ui.rigaForm(gbc, form, row++, "Stato", stato);
        Ui.rigaForm(gbc, form, row++, "Evasione", evaso);
        Ui.rigaForm(gbc, form, row, "Note", note);
        data.addActionListener(e -> aggiornaNumero());
        serie.addActionListener(e -> aggiornaNumero());
        serie.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusLost(java.awt.event.FocusEvent e) { aggiornaNumero(); }
        });

        JButton addLine = new JButton("Aggiungi riga");
        JButton editLine = new JButton("Modifica riga");
        JButton removeLine = new JButton("Rimuovi riga");
        for (JButton button : List.of(addLine, editLine, removeLine)) Ui.styleSecondary(button);
        JPanel lineButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        lineButtons.add(addLine);
        lineButtons.add(editLine);
        lineButtons.add(removeLine);
        addLine.addActionListener(e -> modificaRiga(null, -1));
        editLine.addActionListener(e -> {
            int selected = table.getSelectedRow();
            if (selected < 0) Ui.info(this, "Selezionare una riga.");
            else modificaRiga(lines.get(selected), selected);
        });
        removeLine.addActionListener(e -> {
            int selected = table.getSelectedRow();
            if (selected >= 0) {
                lines.remove(selected);
                aggiornaTabella();
            }
        });
        Ui.styleTable(table);
        JPanel linePanel = new JPanel(new BorderLayout(0, 5));
        linePanel.setBorder(BorderFactory.createTitledBorder("Righe e imponibile"));
        linePanel.add(lineButtons, BorderLayout.NORTH);
        JScrollPane lineScroll = new JScrollPane(table);
        Ui.styleScroll(lineScroll);
        linePanel.add(lineScroll, BorderLayout.CENTER);

        JButton save = new JButton("Salva");
        JButton cancel = new JButton("Annulla");
        Ui.stylePrimary(save);
        Ui.styleSecondary(cancel);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(cancel);
        actions.add(save);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> salva());
        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.add(form, BorderLayout.NORTH);
        center.add(linePanel, BorderLayout.CENTER);
        center.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));
        add(center, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        setSize(800, 680);
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(save);
    }

    private static String title(DocumentoCommerciale.Categoria categoria, DocumentoCommerciale.Tipo tipo,
                                DocumentoCommerciale base, boolean duplicate) {
        String label = categoria == DocumentoCommerciale.Categoria.PREVENTIVO ? "Preventivo" : "Ordine";
        String operation = base == null || duplicate ? "Nuovo " : "Modifica ";
        return operation + label + " — " + tipo.name().toLowerCase();
    }

    private JComponent numeroPanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 0));
        panel.add(serie, BorderLayout.WEST);
        panel.add(numero, BorderLayout.CENTER);
        return panel;
    }

    private void inizializzaControparti() {
        if (tipo == DocumentoCommerciale.Tipo.VENDITA) {
            ClienteDao.findAll().forEach(controparte::addItem);
        } else {
            FornitoreDao.findAll().forEach(controparte::addItem);
        }
        controparte.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                     boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof Cliente cliente) setText(cliente.ragioneSociale());
                else if (value instanceof Fornitore fornitore) setText(fornitore.ragioneSociale());
                return this;
            }
        });
    }

    private void selezionaControparte(long id) {
        for (int i = 0; i < controparte.getItemCount(); i++) {
            Object value = controparte.getItemAt(i);
            long itemId = value instanceof Cliente cliente ? cliente.id() : ((Fornitore) value).id();
            if (itemId == id) {
                controparte.setSelectedIndex(i);
                return;
            }
        }
    }

    private void aggiornaNumero() {
        if (originale != null) {
            numero.setText(originale.numeroFormattato());
            return;
        }
        LocalDate documentDate;
        try {
            documentDate = LocalDate.parse(data.getText().trim());
        } catch (DateTimeParseException ex) {
            numero.setText("Inserire una data valida");
            return;
        }
        try {
            int next = DocumentoCommercialeDao.prossimoNumero(categoria, tipo, serie.getText(), documentDate.getYear());
            numero.setText(documentDate.getYear() + "/" + String.format("%03d", next));
        } catch (RuntimeException ex) {
            numero.setText("Numero non disponibile");
            Ui.error(this, "Impossibile calcolare il numero progressivo: " + ex.getMessage());
        }
    }

    private void modificaRiga(RigaDocumentoCommerciale current, int index) {
        JTextField description = new JTextField(current == null ? "" : current.descrizione(), 25);
        JTextField quantity = new JTextField(current == null ? "1" : current.quantita().toPlainString(), 12);
        JTextField price = new JTextField(current == null ? "0,00" : current.prezzoUnitario().toPlainString(), 12);
        JTextField discount = new JTextField(current == null ? "0" : current.scontoPercentuale().toPlainString(), 12);
        JComboBox<IvaFields.Trattamento> vat = IvaFields.trattamento(
                current == null ? null : current.aliquotaIva(),
                current == null ? "" : current.naturaIva());
        JPanel fields = new JPanel(new GridLayout(0, 2, 8, 6));
        fields.add(new JLabel("Descrizione *")); fields.add(description);
        fields.add(new JLabel("Quantità *")); fields.add(quantity);
        fields.add(new JLabel("Prezzo unitario *")); fields.add(price);
        fields.add(new JLabel("Sconto %")); fields.add(discount);
        fields.add(new JLabel("Tipologia IVA")); fields.add(vat);
        if (JOptionPane.showConfirmDialog(this, fields, "Riga documento",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            RigaDocumentoCommerciale row = new RigaDocumentoCommerciale(
                    current == null ? 0 : current.id(), 0, description.getText().trim(),
                    Ui.bd(quantity.getText()), Ui.bd(price.getText()), Ui.bd(discount.getText()),
                    IvaFields.valoreAliquota(vat), IvaFields.codiceNatura(vat));
            if (row.descrizione().isBlank() || row.descrizione().length() > 300
                    || row.quantita().signum() <= 0 || row.prezzoUnitario().signum() < 0
                    || row.scontoPercentuale().signum() < 0
                    || row.scontoPercentuale().compareTo(new BigDecimal("100")) > 0
                    || row.aliquotaIva().signum() < 0
                    || row.aliquotaIva().compareTo(new BigDecimal("100")) > 0) {
                throw new IllegalArgumentException("Verificare descrizione, quantità, prezzo, sconto e IVA.");
            }
            NaturaIva.daCodice(row.naturaIva());
            if (index < 0) lines.add(row);
            else lines.set(index, row);
            aggiornaTabella();
        } catch (RuntimeException ex) {
            Ui.error(this, "Dati riga non validi: " + ex.getMessage());
        }
    }

    private void aggiornaTabella() {
        lineModel.setRowCount(0);
        BigDecimal total = BigDecimal.ZERO;
        for (RigaDocumentoCommerciale line : lines) {
            lineModel.addRow(new Object[]{line.descrizione(), line.quantita(),
                    Ui.eur(line.prezzoUnitario()), line.scontoPercentuale(), line.aliquotaIva(),
                    NaturaIva.daCodice(line.naturaIva()).toString()});
            total = total.add(line.imponibileRiga());
        }
        setTitle(getTitle().split(" — Imponibile:")[0] + " — Imponibile: " + Ui.eur(total));
    }

    private void salva() {
        try {
            Object selected = controparte.getSelectedItem();
            if (selected == null) throw new IllegalArgumentException("Selezionare un cliente o fornitore.");
            LocalDate documentDate = LocalDate.parse(data.getText().trim());
            LocalDate deliveryDate = consegna.getText().isBlank() ? null : LocalDate.parse(consegna.getText().trim());
            LocalDate validUntil = categoria == DocumentoCommerciale.Categoria.PREVENTIVO
                    && tipo == DocumentoCommerciale.Tipo.VENDITA && !validoFinoAl.getText().isBlank()
                    ? LocalDate.parse(validoFinoAl.getText().trim()) : null;
            DocumentoCommerciale doc = new DocumentoCommerciale();
            if (originale != null) doc.setId(originale.getId());
            doc.setCategoria(categoria);
            doc.setTipo(tipo);
            doc.setSerie(serie.getText());
            doc.setData(documentDate);
            doc.setConsegna(deliveryDate);
            doc.setValidoFinoAl(validUntil);
            doc.setControparteId(selected instanceof Cliente cliente ? cliente.id() : ((Fornitore) selected).id());
            doc.setOggetto(oggetto.getText().trim());
            doc.setRiferimento(riferimento.getText().trim());
            doc.setStato((String) stato.getSelectedItem());
            doc.setEvaso(evaso.isSelected());
            doc.setNote(note.getText().trim());
            doc.getRighe().addAll(lines);
            result = DocumentoCommercialeDao.salva(doc);
            dispose();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile salvare il documento: " + ex.getMessage());
        }
    }

    DocumentoCommerciale risultato() { return result; }
}
