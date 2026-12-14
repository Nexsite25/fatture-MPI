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
import com.pmi.fatture.model.ScadenzaFattura;
import com.pmi.fatture.service.CompanyProfile;
import com.pmi.fatture.service.FatturaService;
import com.pmi.fatture.service.fe.FatturaPaValidator;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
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
    private final DefaultTableModel mRate;
    private final JSpinner spRate = new JSpinner(new SpinnerNumberModel(0, 0, 24, 1));
    private final JLabel lblImp = new JLabel(), lblIva = new JLabel(), lblTot = new JLabel();
    private final List<RigaFattura> righe = new ArrayList<>();
    private final List<ScadenzaFattura> rate = new ArrayList<>();
    private boolean saved = false;
    private Fattura fattura;

    public FatturaEditorDialog(Window owner) {
        super(owner, "Nuova fattura", ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(this);

        // Intestazione
        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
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

        Ui.rigaForm(gbc, form, 0, "Cliente *", cbClienti);
        Ui.rigaForm(gbc, form, 1, "Data (aaaa-mm-gg) *", txtData);
        Ui.rigaForm(gbc, form, 2, "Numero", txtNumero);
        Ui.rigaForm(gbc, form, 3, "Oggetto documento", txtOggetto);
        Ui.rigaForm(gbc, form, 4, "Scadenza (aaaa-mm-gg)", txtScadenza);
        Ui.rigaForm(gbc, form, 5, "Pagamento", txtPagamento);
        Ui.rigaForm(gbc, form, 6, "Note iniziali", new JScrollPane(txtNote));

        // Righe
        mRighe = new DefaultTableModel(
                new String[]{"Descrizione", "Q.tà", "Prezzo", "Sconto %", "IVA %", "Natura IVA", "Importo"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tabRighe = new JTable(mRighe);
        tabRighe.setRowHeight(24);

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

        JButton bAnteprima = new JButton("Anteprima", Ui.icon(Ui.IconName.PRINT, Ui.TEXT, 15));
        Ui.styleSecondary(bAnteprima);
        JButton bSalva = new JButton("Salva fattura", Ui.icon(Ui.IconName.CHECK, Color.WHITE, 15));
        Ui.stylePrimary(bSalva);
        JButton bAnnulla = new JButton("Annulla");
        JPanel sud = new JPanel(new BorderLayout());
        sud.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        sud.add(totali, BorderLayout.WEST);
        JPanel pBtn = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        pBtn.add(bAnnulla);
        pBtn.add(bAnteprima);
        pBtn.add(bSalva);
        sud.add(pBtn, BorderLayout.EAST);

        bAnnulla.addActionListener(e -> dispose());
        bAnteprima.addActionListener(e -> anteprima());
        bSalva.addActionListener(e -> salva());

        mRate = new DefaultTableModel(new String[]{"Rata", "Scadenza", "Importo"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JTable tabRate = new JTable(mRate);
        tabRate.setRowHeight(24);
        JButton bGeneraRate = new JButton("Genera rate uguali");
        Ui.styleSecondary(bGeneraRate);
        bGeneraRate.addActionListener(e -> generaRateUguali());
        JPanel barRate = new JPanel(new FlowLayout(FlowLayout.LEFT));
        barRate.add(new JLabel("N. rate (0 = monoscadenza)"));
        barRate.add(spRate);
        barRate.add(bGeneraRate);
        JPanel ratePanel = new JPanel(new BorderLayout(0, 6));
        ratePanel.add(barRate, BorderLayout.NORTH);
        ratePanel.add(new JScrollPane(tabRate), BorderLayout.CENTER);
        ratePanel.setPreferredSize(new Dimension(0, 140));

        JPanel righePanel = new JPanel(new BorderLayout(0, 6));
        righePanel.add(barRighe, BorderLayout.NORTH);
        righePanel.add(new JScrollPane(tabRighe), BorderLayout.CENTER);

        JPanel documenti = new JPanel(new BorderLayout(0, 8));
        documenti.add(righePanel, BorderLayout.CENTER);
        documenti.add(ratePanel, BorderLayout.SOUTH);

        JPanel centro = new JPanel(new BorderLayout(0, 10));
        centro.add(form, BorderLayout.NORTH);
        centro.add(documenti, BorderLayout.CENTER);
        centro.add(sud, BorderLayout.SOUTH);

        getContentPane().add(centro);
        centro.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        setSize(860, 760);
        setLocationRelativeTo(owner);
        getRootPane().setDefaultButton(bSalva);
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

    private void generaRateUguali() {
        int n = (Integer) spRate.getValue();
        rate.clear();
        if (n <= 0) {
            aggiornaTabellaRate();
            return;
        }
        if (righe.isEmpty()) {
            Ui.error(this, "Aggiungere prima le righe per calcolare il totale.");
            return;
        }
        LocalDate base;
        try {
            base = txtScadenza.getText().isBlank()
                    ? LocalDate.parse(txtData.getText().trim()).plusMonths(1)
                    : LocalDate.parse(txtScadenza.getText().trim());
        } catch (Exception ex) {
            Ui.error(this, "Impostare data/scadenza valide prima di generare le rate.");
            return;
        }
        BigDecimal totale = BigDecimal.ZERO;
        for (RigaFattura r : righe) totale = totale.add(r.imponibileRiga()).add(r.ivaRiga());
        totale = totale.setScale(2, RoundingMode.HALF_UP);
        BigDecimal quota = totale.divide(BigDecimal.valueOf(n), 2, RoundingMode.HALF_UP);
        BigDecimal assegnato = BigDecimal.ZERO;
        for (int i = 1; i <= n; i++) {
            BigDecimal importo = (i == n) ? totale.subtract(assegnato) : quota;
            assegnato = assegnato.add(importo);
            rate.add(new ScadenzaFattura(0, 0, i, base.plusMonths(i - 1L), importo, null, ""));
        }
        aggiornaTabellaRate();
    }

    private void aggiornaTabellaRate() {
        mRate.setRowCount(0);
        for (ScadenzaFattura s : rate) {
            mRate.addRow(new Object[]{s.getNumeroRata(), s.getDataScadenza(), Ui.eur(s.getImporto())});
        }
    }

    private void anteprima() {
        try {
            Fattura bozza = buildBozza(false);
            Cliente cliente = (Cliente) cbClienti.getSelectedItem();
            List<String> errors = FatturaPaValidator.validate(bozza, cliente, CompanyProfile.load());
            new FatturaViewDialog(getOwner(), bozza, errors).setVisible(true);
        } catch (IllegalArgumentException ex) {
            Ui.error(this, ex.getMessage());
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile generare l'anteprima: " + ex.getMessage());
        }
    }

    private Fattura buildBozza(boolean forSave) {
        Cliente cliente = (Cliente) cbClienti.getSelectedItem();
        if (cliente == null) throw new IllegalArgumentException("Selezionare un cliente.");
        LocalDate data;
        LocalDate scadenza;
        try {
            data = LocalDate.parse(txtData.getText().trim());
        } catch (Exception ex) {
            throw new IllegalArgumentException("Data non valida. Formato atteso: aaaa-mm-gg");
        }
        try {
            scadenza = txtScadenza.getText().isBlank()
                    ? null : LocalDate.parse(txtScadenza.getText().trim());
        } catch (Exception ex) {
            throw new IllegalArgumentException("Scadenza non valida. Formato atteso: aaaa-mm-gg");
        }
        if (scadenza != null && scadenza.isBefore(data)) {
            throw new IllegalArgumentException("La scadenza non può precedere la data della fattura.");
        }
        if (righe.isEmpty()) throw new IllegalArgumentException("Aggiungere almeno una riga alla fattura.");
        if (txtOggetto.getText().trim().length() > 255) {
            throw new IllegalArgumentException("L'oggetto può contenere al massimo 255 caratteri.");
        }
        if (txtPagamento.getText().trim().length() > 100) {
            throw new IllegalArgumentException("La modalità di pagamento può contenere al massimo 100 caratteri.");
        }
        if (txtNote.getText().trim().length() > 500) {
            throw new IllegalArgumentException("Le note possono contenere al massimo 500 caratteri.");
        }

        int numero = forSave
                ? FatturaDao.prossimoNumero(data.getYear())
                : Math.max(1, parseNumeroProvvisorio(data.getYear()));
        Fattura f = new Fattura();
        f.setNumero(numero);
        f.setAnno(data.getYear());
        f.setData(data);
        f.setOggetto(txtOggetto.getText().trim());
        f.setDataScadenza(scadenza);
        f.setClienteId(cliente.id());
        f.setClienteDenominazione(cliente.ragioneSociale());
        f.setClienteEmail(cliente.email());
        f.setClienteIndirizzo(cliente.indirizzo());
        f.setClienteCap(cliente.cap());
        f.setClienteCitta(cliente.citta());
        f.setClienteProvincia(cliente.provincia());
        f.setClientePiva(cliente.piva());
        f.setClienteCf(cliente.cf());
        f.setClienteTelefono(cliente.telefono());
        f.setStato(Fattura.EMESSA);
        f.setStatoFe(Fattura.FE_BOZZA);
        f.setPagamento(txtPagamento.getText().trim());
        f.setNote(txtNote.getText().trim());
        f.getRighe().addAll(righe);
        f.getScadenze().addAll(rate);
        return f;
    }

    private int parseNumeroProvvisorio(int anno) {
        String raw = txtNumero.getText().trim();
        if (raw.isBlank()) return FatturaDao.prossimoNumero(anno);
        try {
            return Integer.parseInt(raw.replaceAll("\\D+", ""));
        } catch (NumberFormatException ex) {
            return FatturaDao.prossimoNumero(anno);
        }
    }

    private void salva() {
        try {
            Fattura f = buildBozza(true);
            fattura = FatturaService.salva(f);
            saved = true;
            dispose();
        } catch (IllegalArgumentException ex) {
            Ui.error(this, ex.getMessage());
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
