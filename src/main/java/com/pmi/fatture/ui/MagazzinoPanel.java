package com.pmi.fatture.ui;

import com.pmi.fatture.config.AppRole;
import com.pmi.fatture.db.MagazzinoDao;
import com.pmi.fatture.service.MagazzinoService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class MagazzinoPanel extends JPanel {
    private final DefaultTableModel model = new DefaultTableModel(
            new String[]{"Codice", "Prodotto", "Giacenza"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable table = new JTable(model);
    private List<MagazzinoDao.Giacenza> rows = List.of();

    public MagazzinoPanel() {
        setLayout(new BorderLayout(0, 10));
        setBackground(Ui.CANVAS);
        setBorder(BorderFactory.createEmptyBorder(16, 20, 20, 20));

        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        toolbar.setOpaque(false);
        JButton refresh = new JButton("Aggiorna");
        JButton rettifica = new JButton("Rettifica manuale");
        JButton rebuild = new JButton("Ricostruisci da DDT");
        Ui.styleSecondary(refresh);
        Ui.stylePrimary(rettifica);
        Ui.styleSecondary(rebuild);
        toolbar.add(refresh);
        toolbar.add(rettifica);
        toolbar.add(rebuild);
        add(toolbar, BorderLayout.NORTH);

        table.setRowHeight(30);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        add(new JScrollPane(table), BorderLayout.CENTER);

        refresh.addActionListener(e -> refresh());
        rettifica.addActionListener(e -> rettifica());
        rebuild.addActionListener(e -> {
            if (!AppRole.current().canRebuildInventory()) {
                Ui.error(this, "Ricostruzione magazzino riservata al ruolo ADMIN.");
                return;
            }
            if (!Ui.conferma(this, "Ricostruire i movimenti magazzino da tutti i DDT?\n"
                    + "I movimenti DDT esistenti verranno sostituiti. Le rettifiche manuali restano.")) {
                return;
            }
            try {
                int n = MagazzinoService.ricostruisciDaDdt();
                Ui.info(this, "Creati " + n + " movimenti da DDT (match per descrizione prodotto).");
                refresh();
            } catch (RuntimeException ex) {
                Ui.error(this, ex.getMessage());
            }
        });
        refresh();
    }

    public void refresh() {
        new SwingWorker<List<MagazzinoDao.Giacenza>, Void>() {
            @Override
            protected List<MagazzinoDao.Giacenza> doInBackground() {
                return MagazzinoService.giacenze();
            }

            @Override
            protected void done() {
                try {
                    rows = get();
                    model.setRowCount(0);
                    for (MagazzinoDao.Giacenza g : rows) {
                        model.addRow(new Object[]{g.codice(), g.descrizione(), g.quantita()});
                    }
                } catch (Exception ex) {
                    Ui.error(MagazzinoPanel.this, "Impossibile caricare il magazzino: "
                            + (ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage()));
                }
            }
        }.execute();
    }

    private void rettifica() {
        int row = table.getSelectedRow();
        if (row < 0) {
            Ui.info(this, "Selezionare un prodotto.");
            return;
        }
        MagazzinoDao.Giacenza g = rows.get(row);
        String value = JOptionPane.showInputDialog(this,
                "Quantità rettifica (+ carico, - scarico) per \"" + g.descrizione() + "\":", "0");
        if (value == null) return;
        try {
            BigDecimal qta = new BigDecimal(value.trim().replace(',', '.'));
            MagazzinoService.registra(g.prodottoId(), LocalDate.now(), qta, "RETTIFICA",
                    "Manuale", null, "");
            refresh();
        } catch (RuntimeException ex) {
            Ui.error(this, "Rettifica non valida: " + ex.getMessage());
        }
    }
}
