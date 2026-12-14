package com.pmi.fatture.ui;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.db.DocumentoTrasportoDao;
import com.pmi.fatture.service.DocumentoTrasportoService;
import com.pmi.fatture.service.NotaCreditoService;
import com.pmi.fatture.db.FatturaDao;
import com.pmi.fatture.db.FornitoreDao;
import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.NotaCredito;
import com.pmi.fatture.service.DocumentoHtml;
import com.pmi.fatture.service.HtmlPdfExporter;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class DocumentiTrasportoPanel extends CrudPanel<DocumentoTrasporto> {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private JComboBox<String> tipoFilter;
    private JPanel actionRowOne;
    private JPanel actionRowTwo;
    private final JTextField dal = new JTextField(10);
    private final JTextField al = new JTextField(10);
    private final JTextField controparte = new JTextField(14);
    private final JTextField causale = new JTextField(12);
    private final JComboBox<String> fatturato = new JComboBox<>(new String[]{"Qualsiasi", "Fatturati", "Da fatturare"});
    private LocalDate dataDal;
    private LocalDate dataAl;
    private String filtroControparte;
    private String filtroCausale;

    public DocumentiTrasportoPanel() {
        super("Documenti di trasporto", new String[]{
                "Serie", "Numero", "Fattura", "Data", "Cliente / Fornitore",
                "Note", "Totale imponibile", "Allegati"
        });
        configuraFiltri();
    }

    @Override
    protected void addExtraButtons(JToolBar bar) {
        tipoFilter = new JComboBox<>(new String[]{"Vendita", "Acquisto"});
        tipoFilter.setToolTipText("Documenti di vendita o di acquisto");
        bar.add(new JLabel("Documenti di: "));
        bar.add(tipoFilter);
        tipoFilter.addActionListener(e -> refresh());

        actionRowOne = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        actionRowOne.setOpaque(false);
        actionRowTwo = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        actionRowTwo.setOpaque(false);
        JButton duplicate = new JButton("Duplica");
        JButton print = new JButton("Stampa");
        JButton pdf = new JButton("PDF");
        JButton attachments = new JButton("Allegati");
        JButton invoice = new JButton("Genera fattura");
        JButton creditNote = new JButton("Nota di credito");
        JButton link = new JButton("Collega a fattura");
        for (JButton button : List.of(duplicate, print, pdf, attachments, invoice, creditNote, link)) {
            Ui.styleSecondary(button);
        }
        actionRowOne.add(duplicate);
        actionRowOne.add(print);
        actionRowOne.add(pdf);
        actionRowOne.add(attachments);
        actionRowTwo.add(invoice);
        actionRowTwo.add(creditNote);
        actionRowTwo.add(link);
        duplicate.addActionListener(e -> duplica());
        print.addActionListener(e -> visualizza(false));
        pdf.addActionListener(e -> visualizza(true));
        attachments.addActionListener(e -> gestisciAllegati());
        invoice.addActionListener(e -> generaFattura());
        creditNote.addActionListener(e -> generaNotaCredito());
        link.addActionListener(e -> collegaFattura());
    }

    private void configuraFiltri() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 3));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel controparteLabel = new JLabel();
        aggiornaEtichettaControparte(controparteLabel);
        row.add(new JLabel("Dal"));
        row.add(dal);
        row.add(new JLabel("Al"));
        row.add(al);
        row.add(controparteLabel);
        row.add(controparte);
        row.add(new JLabel("Causale"));
        row.add(causale);
        row.add(new JLabel("Fatturato"));
        row.add(fatturato);
        JButton apply = new JButton("Applica");
        JButton clear = new JButton("Azzera");
        Ui.stylePrimary(apply);
        Ui.styleSecondary(clear);
        row.add(apply);
        row.add(clear);
        filterBar.setLayout(new BoxLayout(filterBar, BoxLayout.Y_AXIS));
        filterBar.add(row);
        filterBar.add(actionRowOne);
        filterBar.add(actionRowTwo);
        filterBar.setVisible(true);
        apply.addActionListener(e -> applicaFiltri());
        clear.addActionListener(e -> {
            dal.setText("");
            al.setText("");
            controparte.setText("");
            causale.setText("");
            fatturato.setSelectedIndex(0);
            dataDal = null;
            dataAl = null;
            filtroControparte = null;
            filtroCausale = null;
            refresh();
        });
        tipoFilter.addActionListener(e -> aggiornaEtichettaControparte(controparteLabel));
    }

    private void aggiornaEtichettaControparte(JLabel label) {
        label.setText(tipoSelezionato() == DocumentoTrasporto.Tipo.VENDITA ? "Cliente" : "Fornitore");
    }

    private void applicaFiltri() {
        try {
            LocalDate from = parseDate(dal.getText());
            LocalDate to = parseDate(al.getText());
            if (from != null && to != null && from.isAfter(to)) {
                throw new IllegalArgumentException("La data iniziale deve precedere quella finale.");
            }
            dataDal = from;
            dataAl = to;
            filtroControparte = controparte.getText().trim();
            filtroCausale = causale.getText().trim();
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, "Filtro non valido: " + ex.getMessage() + "\nUsare il formato aaaa-mm-gg.");
        }
    }

    private static LocalDate parseDate(String value) {
        return value.isBlank() ? null : LocalDate.parse(value.trim());
    }

    private DocumentoTrasporto.Tipo tipoSelezionato() {
        return tipoFilter != null && tipoFilter.getSelectedIndex() == 1
                ? DocumentoTrasporto.Tipo.ACQUISTO : DocumentoTrasporto.Tipo.VENDITA;
    }

    @Override
    protected List<DocumentoTrasporto> load() {
        Boolean invoiced = switch (fatturato == null ? 0 : fatturato.getSelectedIndex()) {
            case 1 -> true;
            case 2 -> false;
            default -> null;
        };
        return DocumentoTrasportoService.findAll(tipoSelezionato(), dataDal, dataAl,
                filtroControparte, filtroCausale, invoiced);
    }

    @Override
    protected Object[] row(DocumentoTrasporto d) {
        String fattura = d.getFatturaNumero().isBlank() ? "No" : d.getFatturaNumero();
        return new Object[]{d.getSerie(), d.getAnno() + "/" + String.format("%03d", d.getNumero()), fattura,
                d.getData().format(DATE_FORMAT), d.getControparte(), d.getNote(),
                Ui.eur(d.imponibile()), d.getAllegati()};
    }

    @Override
    protected void onAdd() {
        if (tipoSelezionato() == DocumentoTrasporto.Tipo.VENDITA && ClienteDao.findAll().isEmpty()) {
            Ui.info(this, "Creare prima almeno un cliente nella sezione Clienti.");
            return;
        }
        if (tipoSelezionato() == DocumentoTrasporto.Tipo.ACQUISTO && FornitoreDao.findAll().isEmpty()) {
            Ui.info(this, "Creare prima almeno un fornitore nella sezione Fornitori.");
            return;
        }
        DocumentoTrasportoEditorDialog dialog = new DocumentoTrasportoEditorDialog(
                SwingUtilities.getWindowAncestor(this), tipoSelezionato(), null);
        dialog.setVisible(true);
        if (dialog.risultato() != null) refresh();
    }

    @Override
    protected void onEdit(DocumentoTrasporto row) {
        DocumentoTrasporto d = DocumentoTrasportoService.findById(row.getId());
        if (d == null) return;
        if (d.getFatturaId() != null || !d.getFattureFornitore().isEmpty()) {
            Ui.info(this, "Scollegare prima le fatture associate per modificare il DDT.");
            return;
        }
        DocumentoTrasportoEditorDialog dialog = new DocumentoTrasportoEditorDialog(
                SwingUtilities.getWindowAncestor(this), d.getTipo(), d);
        dialog.setVisible(true);
        if (dialog.risultato() != null) refresh();
    }

    @Override
    protected void onDelete(DocumentoTrasporto d) {
        if (!Ui.conferma(this, "Eliminare il DDT " + d.numeroFormattato()
                + " e i relativi allegati? L'operazione non è reversibile.")) return;
        try {
            DocumentoTrasportoService.elimina(d.getId());
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private DocumentoTrasporto selezionatoCompleto() {
        DocumentoTrasporto selected = selectedItem();
        if (selected == null) {
            Ui.info(this, "Selezionare prima un DDT.");
            return null;
        }
        try {
            DocumentoTrasporto d = DocumentoTrasportoService.findById(selected.getId());
            if (d == null) Ui.error(this, "Il DDT selezionato non è più disponibile.");
            return d;
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
            return null;
        }
    }

    private void duplica() {
        DocumentoTrasporto d = selezionatoCompleto();
        if (d == null) return;
        DocumentoTrasportoEditorDialog dialog = new DocumentoTrasportoEditorDialog(
                SwingUtilities.getWindowAncestor(this), d.getTipo(), d, true);
        dialog.setVisible(true);
        if (dialog.risultato() != null) refresh();
    }

    private void visualizza(boolean esportaPdf) {
        DocumentoTrasporto d = selezionatoCompleto();
        if (d == null) return;
        if (!esportaPdf) {
            new DocumentoViewDialog(SwingUtilities.getWindowAncestor(this), d).setVisible(true);
            return;
        }
        JFileChooser chooser = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
        chooser.setSelectedFile(new java.io.File("DDT-" + d.numeroFormattato().replace('/', '-') + ".pdf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            HtmlPdfExporter.esporta(DocumentoHtml.of(d), chooser.getSelectedFile().toPath());
            Ui.info(this, "PDF esportato in:\n" + chooser.getSelectedFile().getAbsolutePath());
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void gestisciAllegati() {
        DocumentoTrasporto d = selezionatoCompleto();
        if (d != null) {
            AllegatiDdtDialog.apri(SwingUtilities.getWindowAncestor(this), d.getId());
            refresh();
        }
    }

    private void generaFattura() {
        DocumentoTrasporto d = selezionatoCompleto();
        if (d == null) return;
        if (d.getTipo() != DocumentoTrasporto.Tipo.VENDITA) {
            Ui.info(this, "I DDT di acquisto si collegano a fatture fornitore ricevute.");
            return;
        }
        if (d.getFatturaId() != null) {
            Ui.info(this, "DDT già collegato alla fattura " + d.getFatturaNumero() + ".");
            return;
        }
        if (!Ui.conferma(this, "Generare una fattura di vendita dal DDT " + d.numeroFormattato() + "?")) return;
        try {
            DocumentoTrasportoService.creaFattura(d);
            refresh();
            Ui.info(this, "Fattura generata dal DDT.");
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void generaNotaCredito() {
        DocumentoTrasporto d = selezionatoCompleto();
        if (d == null) return;
        if (d.getTipo() != DocumentoTrasporto.Tipo.VENDITA) {
            Ui.info(this, "Le note di credito vengono emesse per i DDT di vendita.");
            return;
        }
        if (d.getFatturaId() == null) {
            Ui.info(this, "Collegare prima il DDT a una fattura attiva.");
            return;
        }
        try {
            if (d.getNotaCreditoId() != null) {
                NotaCredito existing = NotaCreditoService.findById(d.getNotaCreditoId());
                if (existing != null) new DocumentoViewDialog(SwingUtilities.getWindowAncestor(this), existing).setVisible(true);
                return;
            }
            java.math.BigDecimal residuo = DocumentoTrasportoService.residuoFattura(d.getFatturaId());
            NotaCreditoEditorDialog editor = new NotaCreditoEditorDialog(
                    SwingUtilities.getWindowAncestor(this), d, residuo);
            editor.setVisible(true);
            if (editor.risultato() == null) return;
            var result = editor.risultato();
            long id = NotaCreditoService.crea(
                    d, result.righe(), result.causale(), result.note());
            refresh();
            NotaCredito nota = NotaCreditoService.findById(id);
            if (nota == null) throw new IllegalStateException("Nota di credito non trovata dopo il salvataggio.");
            new DocumentoViewDialog(SwingUtilities.getWindowAncestor(this), nota).setVisible(true);
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void collegaFattura() {
        DocumentoTrasporto d = selezionatoCompleto();
        if (d != null) {
            CollegamentoFatturaDialog.apri(SwingUtilities.getWindowAncestor(this), d, this::refresh);
            refresh();
        }
    }
}
