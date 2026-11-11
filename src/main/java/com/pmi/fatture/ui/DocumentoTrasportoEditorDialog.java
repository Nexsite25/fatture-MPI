package com.pmi.fatture.ui;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.db.DocumentoTrasportoDao;
import com.pmi.fatture.db.FornitoreDao;
import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.Fornitore;
import com.pmi.fatture.model.NaturaIva;
import com.pmi.fatture.model.RigaDocumentoTrasporto;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

final class DocumentoTrasportoEditorDialog extends JDialog {
    private final DocumentoTrasporto.Tipo tipo;
    private final DocumentoTrasporto originale;
    private final JComboBox<Object> controparte = new JComboBox<>();
    private final JTextField data = new JTextField(LocalDate.now().toString(), 10);
    private final JTextField serie = new JTextField(7);
    private final JTextField numero = new JTextField(10);
    private final JTextField destinazione = new JTextField(28);
    private final JTextField causale = new JTextField(28);
    private final JTextField note = new JTextField(28);
    private final DefaultTableModel righeModel = new DefaultTableModel(
            new String[]{"Descrizione", "Q.tà", "Prezzo unitario", "Sconto %", "IVA %", "Natura IVA"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable righeTable = new JTable(righeModel);
    private final List<RigaDocumentoTrasporto> righe = new ArrayList<>();
    private DocumentoTrasporto result;

    DocumentoTrasportoEditorDialog(Window owner, DocumentoTrasporto.Tipo tipo, DocumentoTrasporto originale) {
        this(owner, tipo, originale, false);
    }

    DocumentoTrasportoEditorDialog(Window owner, DocumentoTrasporto.Tipo tipo, DocumentoTrasporto originale,
                                   boolean duplicazione) {
        super(owner, originale == null || duplicazione ? "Nuovo DDT " + tipo.name().toLowerCase()
                : "Modifica DDT " + originale.numeroFormattato(), ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        this.tipo = tipo;
        this.originale = duplicazione ? null : originale;
        inizializzaControparti();
        serie.setText(originale == null ? (tipo == DocumentoTrasporto.Tipo.ACQUISTO ? "A" : "") : originale.getSerie());
        numero.setEditable(false);
        if (originale == null) aggiornaNumero();
        else {
            data.setText(originale.getData().toString());
            numero.setText(duplicazione ? "—" : Integer.toString(originale.getNumero()));
            destinazione.setText(originale.getDestinazioneMerce());
            causale.setText(originale.getCausale());
            note.setText(originale.getNote());
            originale.getRighe().forEach(this::aggiungiRiga);
            selezionaControparte(originale.getControparteId());
            if (duplicazione) aggiornaNumero();
        }

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, form, 0, tipo == DocumentoTrasporto.Tipo.VENDITA ? "Cliente *" : "Fornitore *", controparte);
        Ui.rigaForm(gbc, form, 1, "Data (aaaa-mm-gg) *", data);
        Ui.rigaForm(gbc, form, 2, "Serie", serie);
        Ui.rigaForm(gbc, form, 3, "Numero", numero);
        Ui.rigaForm(gbc, form, 4, "Destinazione merce", destinazione);
        Ui.rigaForm(gbc, form, 5, "Causale", causale);
        Ui.rigaForm(gbc, form, 6, "Note", note);

        Ui.styleTable(righeTable);
        JButton addRow = new JButton("Aggiungi riga");
        JButton editRow = new JButton("Modifica riga");
        JButton removeRow = new JButton("Rimuovi riga");
        Ui.styleSecondary(addRow);
        Ui.styleSecondary(editRow);
        Ui.styleSecondary(removeRow);
        JPanel rowActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        rowActions.add(addRow);
        rowActions.add(editRow);
        rowActions.add(removeRow);
        addRow.addActionListener(e -> modificaRiga(null, -1));
        editRow.addActionListener(e -> {
            int row = righeTable.getSelectedRow();
            if (row < 0) Ui.info(this, "Selezionare una riga.");
            else modificaRiga(righe.get(row), row);
        });
        removeRow.addActionListener(e -> {
            int row = righeTable.getSelectedRow();
            if (row >= 0) {
                righe.remove(row);
                aggiornaTabella();
            }
        });

        JPanel lines = new JPanel(new BorderLayout(0, 5));
        lines.add(rowActions, BorderLayout.NORTH);
        JScrollPane righeScroll = new JScrollPane(righeTable);
        Ui.styleScroll(righeScroll);
        lines.add(righeScroll, BorderLayout.CENTER);
        lines.setBorder(BorderFactory.createTitledBorder("Righe del documento"));

        JButton save = new JButton("Salva DDT");
        Ui.stylePrimary(save);
        JButton cancel = new JButton("Annulla");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(cancel);
        actions.add(save);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> salva());

        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.add(form, BorderLayout.NORTH);
        center.add(lines, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        center.setBorder(BorderFactory.createEmptyBorder(12, 14, 8, 14));
        data.addActionListener(e -> aggiornaNumero());
        serie.addActionListener(e -> aggiornaNumero());
        setSize(800, 650);
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(save);
    }

    private void inizializzaControparti() {
        if (tipo == DocumentoTrasporto.Tipo.VENDITA) {
            for (Cliente c : ClienteDao.findAll()) controparte.addItem(c);
        } else {
            for (Fornitore f : FornitoreDao.findAll()) controparte.addItem(f);
        }
        controparte.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                     boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof Cliente c) setText(c.ragioneSociale() + " — " + c.citta());
                if (value instanceof Fornitore f) setText(f.ragioneSociale() + " — " + f.citta());
                return this;
            }
        });
    }

    private void selezionaControparte(long id) {
        for (int i = 0; i < controparte.getItemCount(); i++) {
            Object value = controparte.getItemAt(i);
            long itemId = value instanceof Cliente c ? c.id() : ((Fornitore) value).id();
            if (itemId == id) {
                controparte.setSelectedIndex(i);
                return;
            }
        }
    }

    private void aggiornaNumero() {
        if (originale != null) return;
        LocalDate date;
        try {
            date = LocalDate.parse(data.getText().trim());
        } catch (DateTimeParseException ex) {
            numero.setText("—");
            return;
        }
        try {
            numero.setText(Integer.toString(
                    DocumentoTrasportoDao.prossimoNumero(tipo, serie.getText(), date.getYear())));
        } catch (RuntimeException ex) {
            numero.setText("—");
            Ui.error(this, "Impossibile calcolare il numero DDT: " + ex.getMessage());
        }
    }

    private void modificaRiga(RigaDocumentoTrasporto current, int index) {
        RigaDdtDialog dialog = new RigaDdtDialog(this, current);
        dialog.setVisible(true);
        if (dialog.risultato() == null) return;
        if (index < 0) righe.add(dialog.risultato());
        else righe.set(index, dialog.risultato());
        aggiornaTabella();
    }

    private void aggiungiRiga(RigaDocumentoTrasporto riga) {
        righe.add(new RigaDocumentoTrasporto(0, 0, riga.descrizione(), riga.quantita(),
                riga.prezzoUnitario(), riga.scontoPercentuale(), riga.aliquotaIva(), riga.naturaIva()));
        aggiornaTabella();
    }

    private void aggiornaTabella() {
        righeModel.setRowCount(0);
        for (RigaDocumentoTrasporto r : righe) {
            righeModel.addRow(new Object[]{r.descrizione(), r.quantita(), r.prezzoUnitario(),
                    r.scontoPercentuale(), r.aliquotaIva(), NaturaIva.daCodice(r.naturaIva()).toString()});
        }
    }

    private void salva() {
        try {
            LocalDate d = LocalDate.parse(data.getText().trim());
            Object selected = controparte.getSelectedItem();
            if (selected == null) throw new IllegalArgumentException("Selezionare un cliente o fornitore.");
            if (destinazione.getText().trim().length() > 255
                    || causale.getText().trim().length() > 120 || note.getText().trim().length() > 500) {
                throw new IllegalArgumentException("Destinazione, causale o note superano la lunghezza massima.");
            }
            DocumentoTrasporto doc = new DocumentoTrasporto();
            if (originale != null) doc.setId(originale.getId());
            doc.setTipo(tipo);
            doc.setSerie(serie.getText());
            doc.setNumero(originale == null
                    ? DocumentoTrasportoDao.prossimoNumero(tipo, serie.getText(), d.getYear())
                    : originale.getNumero());
            doc.setAnno(d.getYear());
            doc.setData(d);
            doc.setControparteId(selected instanceof Cliente c ? c.id() : ((Fornitore) selected).id());
            doc.setDestinazioneMerce(destinazione.getText().trim());
            doc.setCausale(causale.getText().trim());
            doc.setNote(note.getText().trim());
            doc.getRighe().addAll(righe);
            result = DocumentoTrasportoDao.salva(doc);
            dispose();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile salvare il DDT: " + ex.getMessage());
        }
    }

    DocumentoTrasporto risultato() { return result; }
}

final class RigaDdtDialog extends JDialog {
    private final JTextField descrizione = new JTextField(28);
    private final JTextField quantita = new JTextField("1", 12);
    private final JTextField prezzo = new JTextField("0", 12);
    private final JTextField sconto = new JTextField("0", 12);
    private final JComboBox<IvaFields.Trattamento> iva = IvaFields.trattamento(null, "");
    private RigaDocumentoTrasporto result;

    RigaDdtDialog(Window owner, RigaDocumentoTrasporto row) {
        super(owner, row == null ? "Nuova riga DDT" : "Modifica riga DDT", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, form, 0, "Descrizione *", descrizione);
        Ui.rigaForm(gbc, form, 1, "Quantità *", quantita);
        Ui.rigaForm(gbc, form, 2, "Prezzo unitario *", prezzo);
        Ui.rigaForm(gbc, form, 3, "Sconto %", sconto);
        Ui.rigaForm(gbc, form, 4, "Tipologia IVA", iva);
        if (row != null) {
            descrizione.setText(row.descrizione());
            quantita.setText(row.quantita().toPlainString());
            prezzo.setText(row.prezzoUnitario().toPlainString());
            sconto.setText(row.scontoPercentuale().toPlainString());
            iva.setSelectedItem(IvaFields.trattamento(
                    com.pmi.fatture.service.AliquoteIva.disponibili(),
                    row.aliquotaIva(), row.naturaIva()).getSelectedItem());
        }
        JButton save = new JButton("Conferma");
        Ui.stylePrimary(save);
        JButton cancel = new JButton("Annulla");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actions.add(cancel);
        actions.add(save);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> salva());
        add(form, BorderLayout.CENTER);
        add(actions, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(save);
    }

    private void salva() {
        try {
            BigDecimal qty = parse(quantita.getText());
            BigDecimal price = parse(prezzo.getText());
            BigDecimal discount = parse(sconto.getText());
            BigDecimal tax = IvaFields.valoreAliquota(iva);
            if (descrizione.getText().isBlank()) throw new IllegalArgumentException("Descrizione obbligatoria.");
            if (qty.signum() <= 0 || price.signum() < 0 || discount.signum() < 0
                    || discount.compareTo(new BigDecimal("100")) > 0 || tax.signum() < 0
                    || tax.compareTo(new BigDecimal("100")) > 0) {
                throw new IllegalArgumentException("Quantità, prezzo, sconto o IVA non validi.");
            }
            result = new RigaDocumentoTrasporto(0, 0, descrizione.getText().trim(), qty, price, discount, tax,
                    IvaFields.codiceNatura(iva));
            dispose();
        } catch (RuntimeException ex) {
            Ui.error(this, "Valori riga non validi: " + ex.getMessage());
        }
    }

    private static BigDecimal parse(String value) {
        return new BigDecimal(value.trim().replace(',', '.'));
    }

    RigaDocumentoTrasporto risultato() { return result; }
}
