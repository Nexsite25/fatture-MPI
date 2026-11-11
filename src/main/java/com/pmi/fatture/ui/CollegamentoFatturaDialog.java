package com.pmi.fatture.ui;

import com.pmi.fatture.db.DocumentoTrasportoDao;
import com.pmi.fatture.db.FatturaDao;
import com.pmi.fatture.db.FatturaFornitoreDao;
import com.pmi.fatture.model.DocumentoTrasporto;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.model.FatturaFornitore;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;

final class CollegamentoFatturaDialog {
    private static final String[] METODI_PAGAMENTO = {
            "", "Bonifico", "RiBa 30 giorni", "RiBa 60 giorni", "RiBa 90 giorni",
            "Acconto", "Alla consegna", "Al ritiro", "Altro"
    };

    private CollegamentoFatturaDialog() {
    }

    static void apri(Window owner, DocumentoTrasporto ddt, Runnable onChange) {
        if (ddt.getTipo() == DocumentoTrasporto.Tipo.VENDITA) {
            collegaFatturaAttiva(owner, ddt, onChange);
        } else {
            gestisciFattureFornitore(owner, ddt, onChange);
        }
    }

    private static void collegaFatturaAttiva(Window owner, DocumentoTrasporto ddt, Runnable onChange) {
        if (ddt.getFatturaId() != null) {
            Ui.info(owner, "DDT già collegato alla fattura " + ddt.getFatturaNumero() + ".");
            return;
        }
        List<Fattura> fatture = FatturaDao.findAll(null, null, null, null, null,
                        FatturaDao.SortOrder.ISSUED_NEWEST).stream()
                .filter(f -> f.getClienteId() == ddt.getControparteId()).toList();
        if (fatture.isEmpty()) {
            Ui.info(owner, "Nessuna fattura del cliente disponibile. Usare «Genera fattura» per crearne una dal DDT.");
            return;
        }
        JComboBox<Fattura> choices = new JComboBox<>(fatture.toArray(Fattura[]::new));
        choices.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                     boolean selected, boolean focus) {
                super.getListCellRendererComponent(list, value, index, selected, focus);
                if (value instanceof Fattura f) {
                    setText(f.numeroFormattato() + " — " + f.getData() + " — " + Ui.eur(f.totale()));
                }
                return this;
            }
        });
        int answer = JOptionPane.showConfirmDialog(owner, choices, "Collega fattura di vendita",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) return;
        Fattura selected = (Fattura) choices.getSelectedItem();
        if (selected == null) return;
        try {
            DocumentoTrasportoDao.collegaFatturaVendita(ddt.getId(), selected.getId());
            onChange.run();
        } catch (RuntimeException ex) {
            Ui.error(owner, ex.getMessage());
        }
    }

    private static void gestisciFattureFornitore(Window owner, DocumentoTrasporto ddt, Runnable onChange) {
        DefaultListModel<FatturaFornitore> linkedModel = new DefaultListModel<>();
        JList<FatturaFornitore> linked = new JList<>(linkedModel);
        Ui.styleList(linked);
        linked.setVisibleRowCount(5);
        ricaricaCollegate(linkedModel, ddt.getId());
        java.util.Set<Long> linkedIds = ddt.getFattureFornitore().stream()
                .map(FatturaFornitore::id).collect(java.util.stream.Collectors.toSet());
        List<FatturaFornitore> available = FatturaFornitoreDao.findByFornitore(ddt.getControparteId())
                .stream().filter(f -> !linkedIds.contains(f.id())).toList();
        JComboBox<FatturaFornitore> choices = new JComboBox<>(available.toArray(FatturaFornitore[]::new));
        JButton link = new JButton("Collega selezionata");
        JButton unlink = new JButton("Scollega selezionata");
        JButton payment = new JButton("Metodo / scadenza");
        JButton markPaid = new JButton("Segna pagata");
        JButton markOpen = new JButton("Segna da pagare");
        JButton create = new JButton("Registra fattura fornitore");
        JButton close = new JButton("Chiudi");
        Ui.stylePrimary(link);
        Ui.styleSecondary(unlink);
        Ui.styleSecondary(payment);
        Ui.styleSecondary(markPaid);
        Ui.styleSecondary(markOpen);
        Ui.styleSecondary(create);
        JPanel body = new JPanel(new BorderLayout(8, 8));
        body.add(new JLabel("Fatture collegate al DDT:"), BorderLayout.NORTH);
        body.add(new JScrollPane(linked), BorderLayout.CENTER);
        JPanel controls = new JPanel(new GridLayout(0, 1, 4, 4));
        controls.add(choices);
        controls.add(link);
        controls.add(unlink);
        controls.add(payment);
        controls.add(markPaid);
        controls.add(markOpen);
        controls.add(create);
        controls.add(close);
        body.add(controls, BorderLayout.SOUTH);
        JDialog dialog = new JDialog(owner, "Collega a fattura fornitore", Dialog.ModalityType.APPLICATION_MODAL);
        Ui.styleDialog(dialog);
        link.addActionListener(e -> {
            FatturaFornitore selected = (FatturaFornitore) choices.getSelectedItem();
            if (selected == null) {
                Ui.info(dialog, "Nessuna fattura fornitore da collegare.");
                return;
            }
            try {
                DocumentoTrasportoDao.collegaFatturaFornitore(ddt.getId(), selected.id());
                ricaricaCollegate(linkedModel, ddt.getId());
                onChange.run();
            } catch (RuntimeException ex) {
                Ui.error(dialog, ex.getMessage());
            }
        });
        unlink.addActionListener(e -> {
            FatturaFornitore selected = linked.getSelectedValue();
            if (selected == null) {
                Ui.info(dialog, "Selezionare una fattura collegata.");
                return;
            }
            if (!Ui.conferma(dialog, "Scollegare la fattura " + selected.numero() + "?")) return;
            try {
                DocumentoTrasportoDao.scollegaFatturaFornitore(ddt.getId(), selected.id());
                ricaricaCollegate(linkedModel, ddt.getId());
                onChange.run();
            } catch (RuntimeException ex) {
                Ui.error(dialog, ex.getMessage());
            }
        });
        payment.addActionListener(e -> {
            FatturaFornitore selected = linked.getSelectedValue();
            if (selected == null) {
                Ui.info(dialog, "Selezionare una fattura collegata.");
                return;
            }
            aggiornaPagamento(dialog, selected, () -> {
                ricaricaCollegate(linkedModel, ddt.getId());
                onChange.run();
            });
        });
        markPaid.addActionListener(e -> aggiornaStatoPagamento(
                dialog, linked.getSelectedValue(), true, linkedModel, ddt.getId(), onChange));
        markOpen.addActionListener(e -> aggiornaStatoPagamento(
                dialog, linked.getSelectedValue(), false, linkedModel, ddt.getId(), onChange));
        create.addActionListener(e -> {
            FatturaFornitore invoice = registraFattura(dialog, ddt.getControparteId());
            if (invoice == null) return;
            try {
                DocumentoTrasportoDao.collegaFatturaFornitore(ddt.getId(), invoice.id());
                ricaricaCollegate(linkedModel, ddt.getId());
                onChange.run();
            } catch (RuntimeException ex) {
                Ui.error(dialog, ex.getMessage());
            }
        });
        close.addActionListener(e -> dialog.dispose());
        dialog.add(body);
        dialog.setSize(540, 420);
        dialog.setLocationRelativeTo(owner);
        dialog.setVisible(true);
    }

    private static void ricaricaCollegate(DefaultListModel<FatturaFornitore> model, long ddtId) {
        model.clear();
        DocumentoTrasporto fresh = DocumentoTrasportoDao.findById(ddtId);
        if (fresh != null) fresh.getFattureFornitore().forEach(model::addElement);
    }

    private static void aggiornaStatoPagamento(Component owner, FatturaFornitore selected, boolean paid,
                                               DefaultListModel<FatturaFornitore> model, long ddtId,
                                               Runnable onChange) {
        if (selected == null) {
            Ui.info(owner, "Selezionare una fattura collegata.");
            return;
        }
        if (selected.pagata() == paid) {
            Ui.info(owner, paid ? "La fattura risulta già pagata." : "La fattura risulta già da pagare.");
            return;
        }
        String action = paid ? "registrare il pagamento di " : "riaprire ";
        if (!Ui.conferma(owner, "Confermare di " + action + "la fattura " + selected.numero() + "?")) return;
        try {
            FatturaFornitoreDao.segnaPagata(selected.id(), paid);
            ricaricaCollegate(model, ddtId);
            onChange.run();
        } catch (RuntimeException ex) {
            Ui.error(owner, "Impossibile aggiornare il pagamento: " + ex.getMessage());
        }
    }

    static void aggiornaPagamento(Component owner, FatturaFornitore invoice, Runnable onChange) {
        JComboBox<String> method = new JComboBox<>(METODI_PAGAMENTO);
        method.setEditable(true);
        method.setSelectedItem(invoice.metodoPagamento());
        JTextField dueDate = new JTextField(
                invoice.dataScadenza() == null ? "" : invoice.dataScadenza().toString(), 16);
        JPanel form = new JPanel(new GridLayout(0, 2, 7, 5));
        form.add(new JLabel("Metodo di pagamento"));
        form.add(method);
        form.add(new JLabel("Scadenza (aaaa-mm-gg)"));
        form.add(dueDate);
        if (JOptionPane.showConfirmDialog(owner, form, "Metodo e scadenza pagamento",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
        try {
            String selectedMethod = String.valueOf(method.getSelectedItem()).trim();
            LocalDate due = dueDate.getText().isBlank() ? null : LocalDate.parse(dueDate.getText().trim());
            FatturaFornitoreDao.aggiornaPagamento(invoice.id(), selectedMethod, due);
            onChange.run();
        } catch (RuntimeException ex) {
            Ui.error(owner, "Dati di pagamento non validi: " + ex.getMessage());
        }
    }

    private static FatturaFornitore registraFattura(Component owner, long fornitoreId) {
        return FatturaFornitoreEditorDialog.apri(
                SwingUtilities.getWindowAncestor(owner), fornitoreId, null);
    }
}
