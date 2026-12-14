package com.pmi.fatture.ui;

import com.pmi.fatture.db.IvaReportDao;
import com.pmi.fatture.db.VersamentoIvaDao;
import com.pmi.fatture.model.RiepilogoIva;
import com.pmi.fatture.model.VersamentoIva;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

public final class IvaPanel extends JPanel {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final JTextField year = new JTextField(Integer.toString(java.time.LocalDate.now().getYear()), 6);
    private final JComboBox<VersamentoIva.TipoPeriodo> periodType =
            new JComboBox<>(VersamentoIva.TipoPeriodo.values());
    private final DefaultTableModel reportModel = new DefaultTableModel(
            new String[]{"Periodo", "IVA vendite netta", "IVA acquisti dettagliata",
                    "Versamenti registrati", "Differenza informativa"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final DefaultTableModel paymentModel = new DefaultTableModel(
            new String[]{"Periodo", "Data", "Importo", "Riferimento", "Note"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable reportTable = new JTable(reportModel);
    private final JTable paymentTable = new JTable(paymentModel);
    private List<VersamentoIva> payments = List.of();

    public IvaPanel() {
        setLayout(new BorderLayout(0, 10));
        setBackground(Ui.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(14, 18, 18, 18));

        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filter.setOpaque(false);
        filter.add(new JLabel("Anno"));
        filter.add(year);
        filter.add(periodType);
        JButton refresh = new JButton("Aggiorna");
        JButton add = new JButton("Registra versamento");
        JButton edit = new JButton("Modifica");
        JButton delete = new JButton("Elimina");
        Ui.styleSecondary(refresh);
        Ui.stylePrimary(add);
        Ui.styleSecondary(edit);
        Ui.styleSecondary(delete);
        filter.add(refresh);
        filter.add(add);
        filter.add(edit);
        filter.add(delete);
        add(filter, BorderLayout.NORTH);

        reportTable.setRowHeight(27);
        paymentTable.setRowHeight(27);
        reportTable.getTableHeader().setReorderingAllowed(false);
        paymentTable.getTableHeader().setReorderingAllowed(false);
        JLabel summaryTitle = new JLabel("Riepilogo per periodo");
        summaryTitle.setFont(summaryTitle.getFont().deriveFont(Font.BOLD, 14f));
        JPanel summary = new JPanel(new BorderLayout(0, 6));
        summary.setOpaque(false);
        summary.add(summaryTitle, BorderLayout.NORTH);
        summary.add(new JScrollPane(reportTable), BorderLayout.CENTER);

        JLabel paymentsTitle = new JLabel("Versamenti registrati manualmente");
        paymentsTitle.setFont(paymentsTitle.getFont().deriveFont(Font.BOLD, 14f));
        JPanel paymentList = new JPanel(new BorderLayout(0, 6));
        paymentList.setOpaque(false);
        paymentList.add(paymentsTitle, BorderLayout.NORTH);
        paymentList.add(new JScrollPane(paymentTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, summary, paymentList);
        split.setResizeWeight(0.43);
        split.setBorder(null);
        JLabel notice = new JLabel("<html>Dato informativo: IVA vendite netta meno IVA acquisti dettagliata "
                + "e versamenti registrati. Le fatture storiche senza righe non contribuiscono all'IVA acquisti. "
                + "Non è un saldo fiscale: non include crediti, compensazioni o rettifiche.</html>");
        notice.setForeground(Ui.MUTED);
        notice.setBorder(BorderFactory.createEmptyBorder(5, 2, 0, 2));
        JPanel center = new JPanel(new BorderLayout(0, 6));
        center.setOpaque(false);
        center.add(split, BorderLayout.CENTER);
        center.add(notice, BorderLayout.SOUTH);
        add(center, BorderLayout.CENTER);

        refresh.addActionListener(event -> refresh());
        year.addActionListener(event -> refresh());
        periodType.addActionListener(event -> refresh());
        add.addActionListener(event -> modificaVersamento(null));
        edit.addActionListener(event -> {
            VersamentoIva selected = selezionato();
            if (selected != null) modificaVersamento(selected);
        });
        delete.addActionListener(event -> eliminaVersamento());
        paymentTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2) {
                    VersamentoIva selected = selezionato();
                    if (selected != null) modificaVersamento(selected);
                }
            }
        });
    }

    public void refresh() {
        int selectedYear;
        try {
            selectedYear = Integer.parseInt(year.getText().trim());
            VersamentoIva.TipoPeriodo type = (VersamentoIva.TipoPeriodo) periodType.getSelectedItem();
            List<RiepilogoIva> report = IvaReportDao.riepilogo(selectedYear, type);
            payments = VersamentoIvaDao.findByAnno(selectedYear).stream()
                    .filter(payment -> payment.tipoPeriodo() == type).toList();
            reportModel.setRowCount(0);
            for (RiepilogoIva row : report) {
                reportModel.addRow(new Object[]{row.etichetta(), Ui.eur(row.ivaVendite()),
                        Ui.eur(row.ivaAcquisti()),
                        Ui.eur(row.versamentiRegistrati()), Ui.eur(row.differenzaInformativa())});
            }
            paymentModel.setRowCount(0);
            for (VersamentoIva payment : payments) {
                paymentModel.addRow(new Object[]{payment.etichettaPeriodo(),
                        DATE_FORMAT.format(payment.dataVersamento()), Ui.eur(payment.importo()),
                        payment.riferimento(), payment.note()});
            }
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile aggiornare il riepilogo IVA: " + ex.getMessage());
        }
    }

    private void modificaVersamento(VersamentoIva existing) {
        VersamentoIvaDialog dialog = new VersamentoIvaDialog(
                SwingUtilities.getWindowAncestor(this), existing);
        dialog.setVisible(true);
        if (dialog.risultato() == null) return;
        try {
            VersamentoIvaDao.salva(dialog.risultato());
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile salvare il versamento IVA: " + ex.getMessage());
        }
    }

    private void eliminaVersamento() {
        VersamentoIva selected = selezionato();
        if (selected == null || !Ui.conferma(this,
                "Eliminare il versamento IVA del " + DATE_FORMAT.format(selected.dataVersamento()) + "?")) return;
        try {
            VersamentoIvaDao.elimina(selected.id());
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, "Impossibile eliminare il versamento IVA: " + ex.getMessage());
        }
    }

    private VersamentoIva selezionato() {
        int row = paymentTable.getSelectedRow();
        if (row < 0) {
            Ui.info(this, "Selezionare un versamento IVA.");
            return null;
        }
        return payments.get(paymentTable.convertRowIndexToModel(row));
    }
}
