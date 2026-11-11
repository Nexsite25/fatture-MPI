package com.pmi.fatture.ui;

import com.pmi.fatture.db.IvaReportDao;
import com.pmi.fatture.model.RiepilogoIva;
import com.pmi.fatture.model.VersamentoIva;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Font;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

final class IvaDashboardPanel extends JPanel {
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Periodo", "IVA vendite", "IVA acquisti", "Versamenti", "Differenza"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel status = new JLabel(" ");
    private final AtomicLong refreshGeneration = new AtomicLong();

    IvaDashboardPanel() {
        super(new BorderLayout(0, 8));
        setOpaque(false);
        JLabel title = new JLabel("Riepilogo IVA");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 14f));
        add(title, BorderLayout.NORTH);

        Ui.styleTable(table);
        JScrollPane scroll = new JScrollPane(table);
        Ui.styleScroll(scroll);
        ResponsiveTableSupport.configure(table, scroll,
                new int[]{100, 145, 145, 135, 155}, new int[]{75, 105, 105, 100, 110});
        add(scroll, BorderLayout.CENTER);

        status.setHorizontalAlignment(SwingConstants.LEADING);
        status.setForeground(Ui.MUTED);
        add(status, BorderLayout.SOUTH);
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
    }

    void refresh(int year) {
        long generation = refreshGeneration.incrementAndGet();
        status.setText("Aggiornamento del riepilogo IVA…");
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                List<RiepilogoIva> rows =
                        IvaReportDao.riepilogo(year, VersamentoIva.TipoPeriodo.MENSILE);
                SwingUtilities.invokeLater(() -> {
                    if (generation != refreshGeneration.get()) return;
                    model.setRowCount(0);
                    for (RiepilogoIva row : rows) {
                        model.addRow(new Object[]{row.etichetta(), Ui.eur(row.ivaVendite()),
                                Ui.eur(row.ivaAcquisti()), Ui.eur(row.versamentiRegistrati()),
                                Ui.eur(row.differenzaInformativa())});
                    }
                    status.setText("Anno " + year + " · valori informativi");
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    if (generation == refreshGeneration.get()) {
                        status.setText("Impossibile aggiornare il riepilogo IVA: " + ex.getMessage());
                    }
                });
            }
        });
    }
}
