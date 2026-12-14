package com.pmi.fatture.ui;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.db.DocumentoCommercialeDao;
import com.pmi.fatture.service.DocumentoCommercialeService;
import com.pmi.fatture.db.FornitoreDao;
import com.pmi.fatture.model.DocumentoCommerciale;
import com.pmi.fatture.service.DocumentoCommercialeHtml;
import com.pmi.fatture.service.ExcelExporter;
import com.pmi.fatture.service.HtmlPdfExporter;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class PreventiviOrdiniPanel extends JPanel {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String[] STATI = {"Tutti", "BOZZA", "INVIATO", "CONFERMATO",
            "PARZIALE", "EVASO", "ANNULLATO", "CONVERTITO"};
    private final JRadioButton vendita = new JRadioButton("Vendita", true);
    private final JRadioButton acquisto = new JRadioButton("Acquisto");
    private final JComboBox<String> categoria = new JComboBox<>(new String[]{"Tutti", "Preventivo", "Ordine"});
    private final JTextField dal = new JTextField(9);
    private final JTextField al = new JTextField(9);
    private final JTextField controparte = new JTextField(13);
    private final JComboBox<String> stato = new JComboBox<>(STATI);
    private final JComboBox<String> convertito = new JComboBox<>(new String[]{"Qualsiasi", "Da convertire", "Convertiti"});
    private final JComboBox<String> evaso = new JComboBox<>(new String[]{"Qualsiasi", "No", "Sì"});
    private final JTextField cerca = new JTextField(15);
    private final DefaultTableModel tableModel = new DefaultTableModel(new String[]{
            "Serie", "Numero", "Convertito", "Stato", "Data", "Consegna", "Valido fino",
            "Cliente / Fornitore", "Oggetto", "Riferimento", "Totale imponibile", "Evaso", "Allegati"
    }, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(tableModel);
    private List<DocumentoCommerciale> documents = List.of();
    private List<DocumentoCommerciale> visible = List.of();
    private LocalDate dataDal;
    private LocalDate dataAl;
    private String filtroControparte;

    public PreventiviOrdiniPanel() {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(18, 24, 24, 24));
        setBackground(Ui.CANVAS);
        add(toolbar(), BorderLayout.NORTH);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(34);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Ui.BORDER));
        scroll.getViewport().setBackground(Color.WHITE);
        add(scroll, BorderLayout.CENTER);
        table.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2) modificaSelezionato();
            }
        });
        cerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filtraTabella(); }
            @Override public void removeUpdate(DocumentEvent e) { filtraTabella(); }
            @Override public void changedUpdate(DocumentEvent e) { filtraTabella(); }
        });
        refresh();
    }

    private JComponent toolbar() {
        JPanel toolbar = new JPanel();
        toolbar.setOpaque(false);
        toolbar.setLayout(new BoxLayout(toolbar, BoxLayout.Y_AXIS));
        JPanel first = new JPanel(new BorderLayout());
        first.setOpaque(false);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
        actions.setOpaque(false);
        JButton newQuote = button("Nuovo Preventivo", true);
        JButton newOrder = button("Nuovo Ordine", true);
        JButton edit = button("Modifica", false);
        JButton delete = button("Elimina", false);
        JButton duplicate = button("Duplica", false);
        actions.add(newQuote);
        actions.add(newOrder);
        actions.add(edit);
        actions.add(delete);
        actions.add(duplicate);
        JPanel typeFilter = new JPanel(new FlowLayout(FlowLayout.RIGHT, 7, 2));
        typeFilter.setOpaque(false);
        typeFilter.add(new JLabel("Documenti di:"));
        ButtonGroup group = new ButtonGroup();
        group.add(vendita);
        group.add(acquisto);
        typeFilter.add(vendita);
        typeFilter.add(acquisto);
        first.add(actions, BorderLayout.WEST);
        first.add(typeFilter, BorderLayout.EAST);

        JPanel second = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
        second.setOpaque(false);
        JButton print = button("Stampa", false);
        JButton pdf = button("PDF", false);
        JButton excel = button("Excel", false);
        JButton ddt = button("> DDT", false);
        JButton invoice = button("> Fattura", false);
        JButton attachments = button("Allegati", false);
        second.add(print);
        second.add(pdf);
        second.add(excel);
        second.add(ddt);
        second.add(invoice);
        second.add(attachments);
        JButton apply = button("Applica", true);
        JButton clear = button("Azzera", false);
        JPanel filterRows = new JPanel();
        filterRows.setOpaque(false);
        filterRows.setLayout(new BoxLayout(filterRows, BoxLayout.Y_AXIS));
        JPanel firstFilterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 2));
        JPanel secondFilterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 2));
        firstFilterRow.setOpaque(false);
        secondFilterRow.setOpaque(false);
        filtriAggiungi(firstFilterRow, secondFilterRow, apply, clear);
        JPanel search = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 2));
        search.setOpaque(false);
        search.add(new JLabel("Cerca:"));
        search.add(cerca);
        JPanel firstFilterWrapper = new JPanel(new BorderLayout());
        firstFilterWrapper.setOpaque(false);
        firstFilterWrapper.add(firstFilterRow, BorderLayout.WEST);
        firstFilterWrapper.add(search, BorderLayout.EAST);
        filterRows.add(firstFilterWrapper);
        filterRows.add(secondFilterRow);
        toolbar.add(first);
        toolbar.add(second);
        toolbar.add(filterRows);

        newQuote.addActionListener(e -> nuovo(DocumentoCommerciale.Categoria.PREVENTIVO));
        newOrder.addActionListener(e -> nuovo(DocumentoCommerciale.Categoria.ORDINE));
        edit.addActionListener(e -> modificaSelezionato());
        delete.addActionListener(e -> eliminaSelezionato());
        duplicate.addActionListener(e -> duplicaSelezionato());
        print.addActionListener(e -> visualizza(false));
        pdf.addActionListener(e -> visualizza(true));
        excel.addActionListener(e -> esportaExcel());
        ddt.addActionListener(e -> convertiDdt());
        invoice.addActionListener(e -> convertiFattura());
        attachments.addActionListener(e -> gestisciAllegati());
        vendita.addActionListener(e -> refresh());
        acquisto.addActionListener(e -> refresh());
        apply.addActionListener(e -> applicaFiltri());
        clear.addActionListener(e -> {
            dal.setText("");
            al.setText("");
            controparte.setText("");
            categoria.setSelectedIndex(0);
            stato.setSelectedIndex(0);
            convertito.setSelectedIndex(0);
            evaso.setSelectedIndex(0);
            dataDal = null;
            dataAl = null;
            filtroControparte = null;
            refresh();
        });
        return toolbar;
    }

    private void filtriAggiungi(JPanel first, JPanel second, JButton apply, JButton clear) {
        first.add(new JLabel("Tipo"));
        first.add(categoria);
        first.add(new JLabel("Dal"));
        first.add(dal);
        first.add(new JLabel("Al"));
        first.add(al);
        JLabel counterpartyLabel = new JLabel(acquisto.isSelected() ? "Fornitore" : "Cliente");
        first.add(counterpartyLabel);
        first.add(controparte);
        second.add(new JLabel("Stato"));
        second.add(stato);
        second.add(new JLabel("Fatturato"));
        second.add(convertito);
        second.add(new JLabel("Evaso"));
        second.add(evaso);
        second.add(apply);
        second.add(clear);
        acquisto.addActionListener(e -> counterpartyLabel.setText("Fornitore"));
        vendita.addActionListener(e -> counterpartyLabel.setText("Cliente"));
    }

    private JButton button(String text, boolean primary) {
        JButton button = new JButton(text);
        if (primary) Ui.stylePrimary(button);
        else Ui.styleSecondary(button);
        return button;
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
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, "Filtro non valido: " + ex.getMessage() + "\nUsare il formato aaaa-mm-gg.");
        }
    }

    private static LocalDate parseDate(String value) {
        return value.isBlank() ? null : LocalDate.parse(value.trim());
    }

    public void refresh() {
        try {
            Boolean isConverted = switch (convertito.getSelectedIndex()) {
                case 1 -> false;
                case 2 -> true;
                default -> null;
            };
            Boolean isFulfilled = switch (evaso.getSelectedIndex()) {
                case 1 -> false;
                case 2 -> true;
                default -> null;
            };
            String selectedCategory = (String) categoria.getSelectedItem();
            List<DocumentoCommerciale.Categoria> categories = selectedCategory == null || "Tutti".equals(selectedCategory)
                    ? List.of(DocumentoCommerciale.Categoria.values())
                    : List.of(DocumentoCommerciale.Categoria.valueOf(
                    "Preventivo".equals(selectedCategory) ? "PREVENTIVO" : "ORDINE"));
            documents = new ArrayList<>();
            for (DocumentoCommerciale.Categoria category : categories) {
                documents.addAll(DocumentoCommercialeService.findAll(category,
                        acquisto.isSelected() ? DocumentoCommerciale.Tipo.ACQUISTO : DocumentoCommerciale.Tipo.VENDITA,
                        dataDal, dataAl, filtroControparte, (String) stato.getSelectedItem(),
                        isConverted, isFulfilled));
            }
            filtraTabella();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile caricare i preventivi e gli ordini: " + ex.getMessage());
        }
    }

    private void filtraTabella() {
        String term = cerca.getText().trim().toLowerCase();
        visible = documents.stream().filter(doc -> String.join(" ",
                doc.getSerie(), doc.numeroFormattato(), doc.getConversione(), doc.getStato(),
                doc.getData().toString(), doc.getConsegna() == null ? "" : doc.getConsegna().toString(),
                doc.getValidoFinoAl() == null ? "" : doc.getValidoFinoAl().toString(),
                doc.getControparte(), doc.getOggetto(), doc.getRiferimento(), doc.imponibile().toPlainString(),
                doc.isEvaso() ? "evaso sì" : "evaso no", Integer.toString(doc.getAllegati()))
                .toLowerCase().contains(term)).toList();
        tableModel.setRowCount(0);
        for (DocumentoCommerciale doc : visible) {
            tableModel.addRow(new Object[]{doc.getSerie(), doc.numeroFormattato(),
                    doc.getConversione().isBlank() ? "No" : doc.getConversione(), doc.getStato(),
                    doc.getData().format(DATE), doc.getConsegna() == null ? "" : doc.getConsegna().format(DATE),
                    doc.getValidoFinoAl() == null ? "" : doc.getValidoFinoAl().format(DATE),
                    doc.getControparte(), doc.getOggetto(), doc.getRiferimento(), Ui.eur(doc.imponibile()),
                    doc.isEvaso() ? "Sì" : "No", doc.getAllegati()});
        }
    }

    private DocumentoCommerciale selected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= visible.size()) {
            Ui.info(this, "Selezionare prima un documento.");
            return null;
        }
        try {
            DocumentoCommerciale full = DocumentoCommercialeService.findById(visible.get(row).getId());
            if (full == null) Ui.error(this, "Il documento selezionato non è più disponibile.");
            return full;
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
            return null;
        }
    }

    private void nuovo(DocumentoCommerciale.Categoria type) {
        DocumentoCommerciale.Tipo direction = acquisto.isSelected()
                ? DocumentoCommerciale.Tipo.ACQUISTO : DocumentoCommerciale.Tipo.VENDITA;
        if (direction == DocumentoCommerciale.Tipo.VENDITA && ClienteDao.findAll().isEmpty()) {
            Ui.info(this, "Creare prima almeno un cliente.");
            return;
        }
        if (direction == DocumentoCommerciale.Tipo.ACQUISTO && FornitoreDao.findAll().isEmpty()) {
            Ui.info(this, "Creare prima almeno un fornitore.");
            return;
        }
        DocumentoCommercialeEditorDialog dialog = new DocumentoCommercialeEditorDialog(
                SwingUtilities.getWindowAncestor(this), type, direction, null, false);
        dialog.setVisible(true);
        if (dialog.risultato() != null) refresh();
    }

    private void modificaSelezionato() {
        DocumentoCommerciale doc = selected();
        if (doc == null) return;
        if (doc.convertito()) {
            Ui.info(this, "Un documento convertito non può essere modificato.");
            return;
        }
        DocumentoCommercialeEditorDialog dialog = new DocumentoCommercialeEditorDialog(
                SwingUtilities.getWindowAncestor(this), doc.getCategoria(), doc.getTipo(), doc, false);
        dialog.setVisible(true);
        if (dialog.risultato() != null) refresh();
    }

    private void eliminaSelezionato() {
        DocumentoCommerciale doc = selected();
        if (doc == null || !Ui.conferma(this, "Eliminare " + doc.getCategoria().name().toLowerCase()
                + " " + doc.numeroFormattato() + " e i relativi allegati?")) return;
        try {
            DocumentoCommercialeService.elimina(doc.getId());
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void duplicaSelezionato() {
        DocumentoCommerciale doc = selected();
        if (doc == null) return;
        DocumentoCommercialeEditorDialog dialog = new DocumentoCommercialeEditorDialog(
                SwingUtilities.getWindowAncestor(this), doc.getCategoria(), doc.getTipo(), doc, true);
        dialog.setVisible(true);
        if (dialog.risultato() != null) refresh();
    }

    private void visualizza(boolean pdf) {
        DocumentoCommerciale doc = selected();
        if (doc == null) return;
        if (!pdf) {
            new DocumentoViewDialog(SwingUtilities.getWindowAncestor(this), doc).setVisible(true);
            return;
        }
        JFileChooser chooser = new JFileChooser(Path.of(System.getProperty("user.home")).toFile());
        chooser.setSelectedFile(new java.io.File(doc.getCategoria().name() + "-"
                + doc.numeroFormattato().replace('/', '-') + ".pdf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            HtmlPdfExporter.esporta(DocumentoCommercialeHtml.of(doc), chooser.getSelectedFile().toPath());
            Ui.info(this, "PDF esportato in:\n" + chooser.getSelectedFile().getAbsolutePath());
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void esportaExcel() {
        DocumentoCommerciale doc = selected();
        if (doc == null) return;
        String nome = doc.getCategoria().name() + "-" + doc.numeroFormattato().replace('/', '-');
        var percorso = SpreadsheetExportDialog.scegliPercorso(this, nome);
        if (percorso.isEmpty()) return;
        try {
            ExcelExporter.esporta(doc, percorso.get());
            Ui.info(this, "File Excel esportato in:\n" + percorso.get().toAbsolutePath());
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void convertiDdt() {
        DocumentoCommerciale doc = selected();
        if (doc == null || !confermaConversione(doc, "DDT", doc.isDdtCreato())) return;
        try {
            long id = DocumentoCommercialeService.convertiInDdt(doc.getId());
            refresh();
            Ui.info(this, "Creato DDT #" + id + " dal documento " + doc.numeroFormattato() + ".");
        } catch (RuntimeException ex) {
            Ui.error(this, ex.getMessage());
        }
    }

    private void convertiFattura() {
        DocumentoCommerciale doc = selected();
        if (doc == null) return;
        if (doc.getTipo() == DocumentoCommerciale.Tipo.VENDITA) {
            if (!confermaConversione(doc, "fattura attiva", doc.isFatturaVenditaCreata())) return;
            try {
                long id = DocumentoCommercialeService.convertiInFatturaVendita(doc.getId());
                refresh();
                Ui.info(this, "Fattura di vendita creata (ID " + id + ").");
            } catch (RuntimeException ex) {
                Ui.error(this, ex.getMessage());
            }
            return;
        }
        if (doc.getCategoria() != DocumentoCommerciale.Categoria.ORDINE) {
            Ui.info(this, "La registrazione di una fattura fornitore è disponibile dagli ordini di acquisto.");
            return;
        }
        if (doc.isFatturaFornitoreRegistrata()) {
            Ui.info(this, "La fattura fornitore è già stata registrata: " + doc.getConversione() + ".");
            return;
        }
        JTextField number = new JTextField(20);
        JTextField date = new JTextField(LocalDate.now().toString(), 12);
        JTextField dueDate = new JTextField(12);
        JComboBox<String> paymentMethod = new JComboBox<>(new String[]{
                "", "Bonifico bancario", "RiBa 30 giorni", "RiBa 60 giorni", "Acconto", "Altro"
        });
        paymentMethod.setEditable(true);
        JPanel form = new JPanel(new GridLayout(0, 2, 6, 6));
        form.add(new JLabel("Numero fattura fornitore *"));
        form.add(number);
        form.add(new JLabel("Data (aaaa-mm-gg) *"));
        form.add(date);
        form.add(new JLabel("Metodo di pagamento"));
        form.add(paymentMethod);
        form.add(new JLabel("Scadenza (aaaa-mm-gg)"));
        form.add(dueDate);
        if (JOptionPane.showConfirmDialog(this, form, "Registra fattura fornitore",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            long id = DocumentoCommercialeService.convertiInFatturaFornitore(doc.getId(),
                    number.getText().trim(), LocalDate.parse(date.getText().trim()),
                    String.valueOf(paymentMethod.getSelectedItem()).trim(),
                    dueDate.getText().isBlank() ? null : LocalDate.parse(dueDate.getText().trim()));
            refresh();
            Ui.info(this, "Fattura fornitore registrata (ID " + id + ").");
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile registrare la fattura fornitore: " + ex.getMessage());
        }
    }

    private boolean confermaConversione(DocumentoCommerciale doc, String target, boolean alreadyConverted) {
        if (alreadyConverted) {
            Ui.info(this, "Documento già convertito: " + doc.getConversione() + ".");
            return false;
        }
        return Ui.conferma(this, "Convertire " + doc.getCategoria().name().toLowerCase() + " "
                + doc.numeroFormattato() + " in " + target + "?");
    }

    private void gestisciAllegati() {
        DocumentoCommerciale doc = selected();
        if (doc == null) return;
        AllegatiCommercialiDialog.apri(SwingUtilities.getWindowAncestor(this), doc.getId());
        refresh();
    }
}
