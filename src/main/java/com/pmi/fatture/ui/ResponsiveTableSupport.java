package com.pmi.fatture.ui;

import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

final class ResponsiveTableSupport {
    private ResponsiveTableSupport() {
    }

    static void configure(JTable table, JScrollPane scroll, int[] preferredWidths, int[] minimumWidths) {
        if (preferredWidths.length != table.getColumnModel().getColumnCount()
                || minimumWidths.length != preferredWidths.length) {
            throw new IllegalArgumentException("Le larghezze devono corrispondere alle colonne della tabella.");
        }
        for (int column = 0; column < preferredWidths.length; column++) {
            if (minimumWidths[column] <= 0 || preferredWidths[column] < minimumWidths[column]) {
                throw new IllegalArgumentException("Larghezza minima o preferita non valida per la tabella.");
            }
            table.getColumnModel().getColumn(column).setMinWidth(minimumWidths[column]);
            table.getColumnModel().getColumn(column).setPreferredWidth(preferredWidths[column]);
        }
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                updateResizeMode(table, scroll, minimumWidths);
            }
        });
        SwingUtilities.invokeLater(() -> updateResizeMode(table, scroll, minimumWidths));
    }

    private static void updateResizeMode(JTable table, JScrollPane scroll, int[] minimumWidths) {
        long minimumTotal = 0;
        for (int width : minimumWidths) minimumTotal += width;
        int viewportWidth = scroll.getViewport().getWidth();
        int mode = viewportWidth > 0 && viewportWidth < minimumTotal
                ? JTable.AUTO_RESIZE_OFF : JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS;
        if (table.getAutoResizeMode() != mode) table.setAutoResizeMode(mode);
    }
}
