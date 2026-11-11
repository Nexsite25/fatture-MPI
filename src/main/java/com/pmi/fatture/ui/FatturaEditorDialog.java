package com.pmi.fatture.ui;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.db.FatturaDao;
import com.pmi.fatture.db.ImpostazioniDao;
import com.pmi.fatture.db.ProdottoDao;
import com.pmi.fatture.model.Cliente;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.NaturaIva;
import com.pmi.fatture.model.Prodotto;
import com.pmi.fatture.model.RigaFattura;
import com.pmi.fatture.db.FatturaDaoRepository;
import com.pmi.fatture.service.FatturaService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Finestra di emissione di una nuova fattura. */
public class FatturaEditorDialog extends JDialog {

    private final JComboBox<Cliente> cbClienti = new JComboBox<>();
    private final JTextField txtData = new JTextField(LocalDate.now().toString(), 10);
    private final JTextField txtNumero = new JTextField(10);
    private final JTextField txtOggetto = new JTextField(24);
    private final JTextField txtScadenza = new JTextField(10);
    private final JTextField txtPagamento = new JTextField(24);
    private final JTextArea txtNote = new JTextArea(3, 24);
    private final DefaultTableModel mRighe;
    private final JLabel lblImp = new JLabel(), lblIva = new JLabel(), lblTot = new JLabel();
    private final List<RigaFattura> righe = new ArrayList<>();
    private final FatturaService fatturaService = new FatturaService(new FatturaDaoRepository());
    private boolean saved = false;
    private Fattura fattura;

    public FatturaEditorDialog(Window owner) {
        super(owner, "Nuova fattura", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);

        // Intestazione
        JPanel form = new JPanel(new GridBagLayout());
        for (Cliente c : ClienteDao.findAll()) cbClienti.addItem(c);
        cbClienti.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof Cliente cl) setText(cl.ragioneSociale() + " — " + cl.citta());
                return this;
            }
        });
        txtPagamento.setText(ImpostazioniDao.get("fatture.pagamento_default", "Bonifico bancario 30 giorni data fattura"));
        txtNote.setLineWrap(true);
        txtNote.setWrapStyleWord(true);
        txtNumero.setEditable(false);
        aggiornaNumero();

        String[] formLabels = {"Cliente *", "Data (aaaa-mm-gg) *", "Numero",
                "Oggetto documento", "Scadenza (aaaa-mm-gg)", "Pagamento", "Note iniziali"};
        JComponent[] formFields = {cbClienti, txtData, txtNumero, txtOggetto, txtScadenza,
                txtPagamento, new JScrollPane(txtNote)};
        boolean allowTwoColumns = owner != null && owner.getWidth() >= 1200;
        int[] activeColumns = {allowTwoColumns ? 2 : 1};
        Ui.configureResponsiveForm(form, formLabels, formFields, activeColumns[0]);

        // Righe
        mRighe = new DefaultTableModel(
                new String[]{"Descrizione", "Q.tà", "Prezzo", "Sconto %", "IVA %", "Natura IVA", "Importo"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tabRighe = new JTable(mRighe);
        Ui.styleTable(tabRighe);
        JScrollPane righeScroll = new JScrollPane(tabRighe);
        Ui.styleScroll(righeScroll);
        ResponsiveTableSupport.configure(tabRighe, righeScroll,
                new int[]{240, 65, 95, 80, 75, 135, 105},
                new int[]{135, 50, 75, 65, 60, 100, 85});

        JButton bAgg = new JButton("Aggiungi riga", Ui.icon(Ui.IconName.PLUS, Ui.TEXT, 15));
        JButton bMod = new JButton("Modifica", Ui.icon(Ui.IconName.EDIT, Ui.TEXT, 15));
        JButton bRim = new JButton("Rimuovi", Ui.icon(Ui.IconName.DELETE, new Color(186, 62, 68), 15));
        Ui.styleSecondary(bAgg);
        Ui.styleSecondary(bMod);
        Ui.styleSecondary(bRim);
        JPanel barRighe = new JPanel(new FlowLayout(FlowLayout.LEFT));
        barRighe.add(bAgg);
        barRighe.add(bMod);
        barRighe.add(bRim);

        bAgg.addActionListener(e -> {
            RigaDialog rd = new RigaDialog(this, null);
            rd.setVisible(true);
            if (rd.getResult() != null) {
                righe.add(rd.getResult());
                aggiornaTabellaRighe();
            }
        });
        bMod.addActionListener(e -> {
            int r = tabRighe.getSelectedRow();
            if (r < 0) { Ui.info(this, "Selezionare una riga."); return; }
            RigaDialog rd = new RigaDialog(this, righe.get(r));
            rd.setVisible(true);
            if (rd.getResult() != null) {
                righe.set(r, rd.getResult());
                aggiornaTabellaRighe();
            }
        });
        bRim.addActionListener(e -> {
            int r = tabRighe.getSelectedRow();
            if (r >= 0) {
                righe.remove(r);
                aggiornaTabellaRighe();
            }
        });

        // Totali + azioni
        JPanel totali = new JPanel(new GridLayout(1, 6, 10, 0));
        lblTot.setFont(lblTot.getFont().deriveFont(Font.BOLD, 14f));
        totali.add(new JLabel("Imponibile:"));
        totali.add(lblImp);
        totali.add(new JLabel("IVA:"));
        totali.add(lblIva);
        totali.add(new JLabel("Totale:"));
        totali.add(lblTot);

        JButton bSalva = new JButton("Salva fattura", Ui.icon(Ui.IconName.CHECK, Color.WHITE, 15));
        Ui.stylePrimary(bSalva);
        JButton bAnnulla = new JButton("Annulla");
        JPanel sud = new JPanel(new BorderLayout());
        sud.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        sud.add(totali, BorderLayout.WEST);
        JPanel pBtn = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pBtn.add(bAnnulla);
        pBtn.add(bSalva);
        sud.add(pBtn, BorderLayout.EAST);

        bAnnulla.addActionListener(e -> dispose());
        bSalva.addActionListener(e -> salva());

        JPanel righePanel = new JPanel(new BorderLayout(0, 6));
        righePanel.add(barRighe, BorderLayout.NORTH);
        righePanel.add(righeScroll, BorderLayout.CENTER);

        JPanel centro = new JPanel(new BorderLayout(0, 10));
        JScrollPane formScroll = new JScrollPane(form,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        formScroll.setBorder(null);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, formScroll, righePanel);
        split.setBorder(null);
        split.setResizeWeight(0.42);
        centro.add(split, BorderLayout.CENTER);
        centro.add(sud, BorderLayout.SOUTH);
        Runnable arrange = () -> {
            boolean sideBySide = getWidth() >= 1100;
            int orientation = sideBySide ? JSplitPane.HORIZONTAL_SPLIT : JSplitPane.VERTICAL_SPLIT;
            if (split.getOrientation() != orientation) split.setOrientation(orientation);
            split.setDividerLocation(sideBySide ? 0.40 : 0.42);
        };

        getContentPane().add(centro);
        centro.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        int dialogWidth = owner == null ? 860 : Math.min(1400, Math.max(860, owner.getWidth() - 80));
        setSize(dialogWidth, 680);
        setLocationRelativeTo(owner);
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                arrange.run();
                int nextColumns = !allowTwoColumns || getWidth() < 780 ? 1
                        : getWidth() >= 860 ? 2 : activeColumns[0];
                if (nextColumns != activeColumns[0]) {
                    activeColumns[0] = nextColumns;
                    Ui.configureResponsiveForm(form, formLabels, formFields, nextColumns);
                    form.revalidate();
                    form.repaint();
                }
            }
        });
        SwingUtilities.invokeLater(arrange);
        getRootPane().setDefaultButton(bSalva);
        int shortcut = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_S, shortcut), "salva");
        getRootPane().getActionMap().put("salva", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { salva(); }
        });
    }

    public FatturaEditorDialog(Window owner, Fattura source) {
        this(owner);
        setTitle("Duplica fattura");
        for (int index = 0; index < cbClienti.getItemCount(); index++) {
            if (cbClienti.getItemAt(index).id() == source.getClienteId()) {
                cbClienti.setSelectedIndex(index);
                break;
            }
        }
        txtData.setText(LocalDate.now().toString());
        txtOggetto.setText(source.getOggetto());
        txtPagamento.setText(source.getPagamento());
        txtNote.setText(source.getNote());
        if (source.getData() != null && source.getDataScadenza() != null) {
            long days = Math.max(0, ChronoUnit.DAYS.between(source.getData(), source.getDataScadenza()));
            txtScadenza.setText(LocalDate.now().plusDays(days).toString());
        }
        for (RigaFattura row : source.getRighe()) {
            righe.add(new RigaFattura(0, 0, row.descrizione(), row.quantita(), row.prezzoUnitario(),
                    row.scontoPercentuale(), row.aliquotaIva(), row.naturaIva()));
        }
        aggiornaNumero();
        aggiornaTabellaRighe();
    }

    private void aggiornaNumero() {
        try {
            LocalDate d = LocalDate.parse(txtData.getText().trim());
            txtNumero.setText(Fattura.formattaNumero(
                    d.getYear(), FatturaDao.prossimoNumero(d.getYear())));
        } catch (Exception ex) {
            txtNumero.setText("—");
        }
    }

    private void aggiornaTabellaRighe() {
        mRighe.setRowCount(0);
        for (RigaFattura r : righe) {
            mRighe.addRow(new Object[]{r.descrizione(), r.quantita(), Ui.eur(r.prezzoUnitario()),
                    r.scontoPercentuale(), r.aliquotaIva(), NaturaIva.daCodice(r.naturaIva()).toString(),
                    Ui.eur(r.imponibileRiga())});
        }
        aggiornaTotali();
    }

    private void aggiornaTotali() {
        java.math.BigDecimal imp = java.math.BigDecimal.ZERO, iva = java.math.BigDecimal.ZERO;
        for (RigaFattura r : righe) {
            imp = imp.add(r.imponibileRiga());
            iva = iva.add(r.ivaRiga());
        }
        lblImp.setText(Ui.eur(imp));
        lblIva.setText(Ui.eur(iva));
        lblTot.setText(Ui.eur(imp.add(iva)));
    }

    private void salva() {
        Cliente cliente = (Cliente) cbClienti.getSelectedItem();
        if (cliente == null) { Ui.error(this, "Selezionare un cliente."); return; }
        LocalDate data;
        LocalDate scadenza;
        try {
            data = LocalDate.parse(txtData.getText().trim());
        } catch (Exception ex) {
            Ui.error(this, "Data non valida. Formato atteso: aaaa-mm-gg");
            return;
        }
        try {
            scadenza = txtScadenza.getText().isBlank()
                    ? null : LocalDate.parse(txtScadenza.getText().trim());
        } catch (Exception ex) {
            Ui.error(this, "Scadenza non valida. Formato atteso: aaaa-mm-gg");
            return;
        }
        if (scadenza != null && scadenza.isBefore(data)) {
            Ui.error(this, "La scadenza non può precedere la data della fattura.");
            return;
        }
        if (righe.isEmpty()) { Ui.error(this, "Aggiungere almeno una riga alla fattura."); return; }
        if (txtOggetto.getText().trim().length() > 255) {
            Ui.error(this, "L'oggetto può contenere al massimo 255 caratteri.");
            txtOggetto.requestFocusInWindow();
            return;
        }
        if (txtPagamento.getText().trim().length() > 100) {
            Ui.error(this, "La modalità di pagamento può contenere al massimo 100 caratteri.");
            txtPagamento.requestFocusInWindow();
            return;
        }
        if (txtNote.getText().trim().length() > 500) {
            Ui.error(this, "Le note possono contenere al massimo 500 caratteri.");
            txtNote.requestFocusInWindow();
            return;
        }

        try {
            Fattura f = new Fattura();
            f.setAnno(data.getYear());
            f.setData(data);
            f.setOggetto(txtOggetto.getText().trim());
            f.setDataScadenza(scadenza);
            f.setClienteId(cliente.id());
            f.setClienteDenominazione(cliente.ragioneSociale());
            f.setStato(Fattura.EMESSA);
            f.setPagamento(txtPagamento.getText().trim());
            f.setNote(txtNote.getText().trim());
            f.getRighe().addAll(righe);

            fattura = fatturaService.salva(f);
            saved = true;
            dispose();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile salvare la fattura: " + ex.getMessage());
        }
    }

    public boolean isSaved() {
        return saved;
    }

    public Fattura getFattura() {
        return fattura;
    }
}

/** Dialog per l'inserimento di una singola riga fattura. */
class RigaDialog extends JDialog {

    private final JComboBox<Object> cbProdotti = new JComboBox<>();
    private final JTextField txtDescrizione = new JTextField(28);
    private final JTextField txtQta = new JTextField("1", 8);
    private final JTextField txtPrezzo = new JTextField("0,00", 10);
    private final JTextField txtSconto = new JTextField("0", 6);
    private final JComboBox<IvaFields.Trattamento> txtIva;
    private RigaFattura result;

    RigaDialog(Window owner, RigaFattura esistente) {
        super(owner, esistente == null ? "Aggiungi riga" : "Modifica riga", ModalityType.APPLICATION_MODAL);

        cbProdotti.addItem(null);
        for (Prodotto p : ProdottoDao.findAll()) cbProdotti.addItem(p);
        cbProdotti.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value == null) setText("— voce personalizzata —");
                else if (value instanceof Prodotto p) setText(p.codice() + "  " + p.descrizione());
                return this;
            }
        });
        txtIva = IvaFields.trattamento(null, "");

        cbProdotti.addActionListener(e -> {
            Object sel = cbProdotti.getSelectedItem();
            if (sel instanceof Prodotto p) {
                txtDescrizione.setText(p.descrizione());
                txtPrezzo.setText(p.prezzo().toPlainString().replace(".", ","));
            }
        });

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        Ui.rigaForm(gbc, form, 0, "Da listino", cbProdotti);
        Ui.rigaForm(gbc, form, 1, "Descrizione *", txtDescrizione);
        Ui.rigaForm(gbc, form, 2, "Quantità *", txtQta);
        Ui.rigaForm(gbc, form, 3, "Prezzo unitario (€) *", txtPrezzo);
        Ui.rigaForm(gbc, form, 4, "Sconto %", txtSconto);
        Ui.rigaForm(gbc, form, 5, "Tipologia IVA", txtIva);

        if (esistente != null) {
            txtDescrizione.setText(esistente.descrizione());
            txtQta.setText(esistente.quantita().toPlainString());
            txtPrezzo.setText(esistente.prezzoUnitario().toPlainString().replace(".", ","));
            txtSconto.setText(esistente.scontoPercentuale().toPlainString());
            txtIva.setSelectedItem(IvaFields.trattamento(
                    com.pmi.fatture.service.AliquoteIva.disponibili(),
                    esistente.aliquotaIva(), esistente.naturaIva()).getSelectedItem());
        }

        JButton bOk = new JButton("OK");
        JButton bAnnulla = new JButton("Annulla");
        JPanel pulsanti = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pulsanti.add(bAnnulla);
        pulsanti.add(bOk);
        bAnnulla.addActionListener(e -> dispose());
        bOk.addActionListener(e -> {
            if (txtDescrizione.getText().isBlank()) {
                Ui.error(this, "La descrizione è obbligatoria.");
                return;
            }
            if (txtDescrizione.getText().trim().length() > 300) {
                Ui.error(this, "La descrizione può contenere al massimo 300 caratteri.");
                txtDescrizione.requestFocusInWindow();
                return;
            }
            try {
                java.math.BigDecimal qta = Ui.bd(txtQta.getText());
                java.math.BigDecimal prezzo = Ui.bd(txtPrezzo.getText());
                java.math.BigDecimal sconto = Ui.bd(txtSconto.getText());
                java.math.BigDecimal iva = IvaFields.valoreAliquota(txtIva);
                String naturaIva = IvaFields.codiceNatura(txtIva);
                if (qta.signum() <= 0 || prezzo.signum() < 0 || sconto.signum() < 0
                        || sconto.compareTo(new java.math.BigDecimal("100")) > 0
                        || iva.signum() < 0
                        || !rientraInFormato(qta, 9, 3)
                        || !rientraInFormato(prezzo, 10, 2)
                        || !rientraInFormato(sconto, 3, 2)
                        || !rientraInFormato(iva, 3, 2)) {
                    throw new NumberFormatException();
                }
                result = new RigaFattura(esistente == null ? 0 : esistente.id(), 0,
                        txtDescrizione.getText().trim(), qta, prezzo, sconto, iva,
                        naturaIva);
            } catch (RuntimeException ex) {
                Ui.error(this, "Valori non validi: quantità > 0, prezzo e aliquota IVA non negativi, "
                        + "sconto tra 0 e 100, natura IVA coerente e precisione compatibile con la fattura. "
                        + ex.getMessage());
                return;
            }
            dispose();
        });

        getContentPane().add(form, BorderLayout.CENTER);
        getContentPane().add(pulsanti, BorderLayout.SOUTH);
        pack();
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(bOk);
    }

    RigaFattura getResult() {
        return result;
    }

    private static boolean rientraInFormato(java.math.BigDecimal valore, int cifreIntere, int decimali) {
        java.math.BigDecimal normalizzato = valore.stripTrailingZeros();
        int scala = Math.max(0, normalizzato.scale());
        int interi = Math.max(0, normalizzato.precision() - normalizzato.scale());
        return scala <= decimali && interi <= cifreIntere;
    }
}
