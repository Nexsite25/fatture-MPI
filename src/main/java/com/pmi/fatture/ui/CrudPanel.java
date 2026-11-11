package com.pmi.fatture.ui;

import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Pannello CRUD generico con barra strumenti, ricerca e tabella.
 * Le sottoclassi definiscono colonne, caricamento dati e azioni.
 */
public abstract class CrudPanel<T> extends JPanel {

    protected final DefaultTableModel tableModel;
    protected final JTable table;
    protected final JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
    private final JTextField txtCerca = new JTextField(14);
    private final AtomicLong refreshGeneration = new AtomicLong();
    private List<T> items = List.of();
    private List<T> visible = List.of();

    protected CrudPanel(String titolo, String[] colonne) {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(18, 24, 24, 24));
        setBackground(Ui.CANVAS);
        txtCerca.putClientProperty("JTextField.placeholderText", "Cerca");
        Ui.styleSearch(txtCerca);

        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(2, 0, 10, 0));
        JButton btnNuovo = new JButton("Nuovo", Ui.icon(Ui.IconName.PLUS, Color.WHITE, 15));
        Ui.stylePrimary(btnNuovo);
        JButton btnModifica = new JButton("Modifica", Ui.icon(Ui.IconName.EDIT, Ui.TEXT, 15));
        Ui.styleSecondary(btnModifica);
        JButton btnElimina = new JButton("Elimina", Ui.icon(Ui.IconName.DELETE, Ui.DESTRUCTIVE, 15));
        Ui.styleSecondary(btnElimina);
        bar.add(btnNuovo);
        bar.add(Box.createHorizontalStrut(7));
        bar.add(btnModifica);
        bar.add(Box.createHorizontalStrut(2));
        bar.add(btnElimina);
        bar.addSeparator();
        addExtraButtons(bar);
        bar.add(Box.createHorizontalGlue());
        JLabel searchIcon = new JLabel(Ui.icon(Ui.IconName.SEARCH, Ui.MUTED, 16));
        searchIcon.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 5));
        bar.add(searchIcon);
        bar.add(txtCerca);

        tableModel = new DefaultTableModel(colonne, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        table = new JTable(tableModel);
        Ui.styleTable(table);

        JPanel center = new JPanel(new BorderLayout(0, 6));
        center.setOpaque(false);
        JPanel toolbar = new JPanel(new BorderLayout(0, 4));
        toolbar.setOpaque(false);
        toolbar.add(bar, BorderLayout.NORTH);
        filterBar.setOpaque(false);
        filterBar.setVisible(false);
        toolbar.add(filterBar, BorderLayout.SOUTH);
        center.add(toolbar, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(table);
        Ui.styleScroll(scroll);
        int[] preferredWidths = new int[colonne.length];
        int[] minimumWidths = new int[colonne.length];
        for (int column = 0; column < colonne.length; column++) {
            preferredWidths[column] = Math.max(110,
                    table.getColumnModel().getColumn(column).getPreferredWidth());
            String heading = colonne[column].toLowerCase(java.util.Locale.ROOT);
            minimumWidths[column] = heading.contains("p.iva") ? 90
                    : heading.contains("totale") || heading.contains("stato") ? 82 : 72;
        }
        ResponsiveTableSupport.configure(table, scroll, preferredWidths, minimumWidths);
        center.add(scroll, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        btnNuovo.addActionListener(e -> onAdd());
        btnModifica.addActionListener(e -> {
            T t = selectedItem();
            if (t == null) Ui.info(this, "Selezionare prima un elemento della tabella.");
            else onEdit(t);
        });
        btnElimina.addActionListener(e -> {
            T t = selectedItem();
            if (t == null) Ui.info(this, "Selezionare prima un elemento della tabella.");
            else onDelete(t);
        });
        txtCerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyFilter(); }
        });
        int shortcut = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_N, shortcut), "nuovo");
        getActionMap().put("nuovo", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { onAdd(); }
        });
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_F, shortcut), "cerca");
        getActionMap().put("cerca", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { txtCerca.requestFocusInWindow(); }
        });
        table.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(
                KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "apri");
        table.getActionMap().put("apri", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                T selected = selectedItem();
                if (selected != null) onEdit(selected);
            }
        });
    }

    /** Permette alle sottoclassi di aggiungere pulsanti alla barra strumenti. */
    protected void addExtraButtons(JToolBar bar) {
    }

    public final void refresh() {
        long generation = refreshGeneration.incrementAndGet();
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                List<T> loaded = List.copyOf(load());
                SwingUtilities.invokeLater(() -> {
                    if (generation != refreshGeneration.get()) return;
                    items = loaded;
                    applyFilter();
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    if (generation == refreshGeneration.get()) {
                        Ui.error(this, "Impossibile aggiornare l'elenco: " + ex.getMessage());
                    }
                });
            }
        });
    }

    private void applyFilter() {
        visible = new ArrayList<>();
        String filtro = txtCerca.getText().trim().toLowerCase();
        tableModel.setRowCount(0);
        for (T t : items) {
            if (matches(t, filtro)) {
                visible.add(t);
                tableModel.addRow(row(t));
            }
        }
    }

    protected boolean matches(T t, String filtro) {
        if (filtro.isEmpty()) return true;
        for (Object o : row(t)) {
            if (o != null && o.toString().toLowerCase().contains(filtro)) return true;
        }
        return false;
    }

    public T selectedItem() {
        int r = table.getSelectedRow();
        return (r >= 0 && r < visible.size()) ? visible.get(r) : null;
    }

    protected abstract List<T> load();

    protected abstract Object[] row(T t);

    protected abstract void onAdd();

    protected abstract void onEdit(T t);

    protected abstract void onDelete(T t);
}
