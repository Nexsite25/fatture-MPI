package com.pmi.fatture.ui;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pannello CRUD generico con barra strumenti, ricerca e tabella.
 * Le sottoclassi definiscono colonne, caricamento dati e azioni.
 */
public abstract class CrudPanel<T> extends JPanel {

    protected final DefaultTableModel tableModel;
    protected final JTable table;
    protected final JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
    private final JTextField txtCerca = new JTextField(14);
    private final AtomicInteger loadGeneration = new AtomicInteger();
    private Timer searchDebounce;
    private SwingWorker<?, ?> activeLoad;
    private List<T> items = List.of();
    private List<T> visible = List.of();

    protected CrudPanel(String titolo, String[] colonne) {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(18, 24, 24, 24));
        setBackground(Ui.CANVAS);
        txtCerca.putClientProperty("JTextField.placeholderText", "Cerca...");
        txtCerca.setPreferredSize(new Dimension(200, 34));
        txtCerca.setFont(Ui.uiFont(12.5f));

        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.setOpaque(false);
        bar.setBorder(BorderFactory.createEmptyBorder(2, 0, 12, 0));
        JButton btnNuovo = new JButton("Nuovo", Ui.icon(Ui.IconName.PLUS, Color.WHITE, 15));
        Ui.stylePrimary(btnNuovo);
        JButton btnModifica = new JButton("Modifica", Ui.icon(Ui.IconName.EDIT, Ui.TEXT, 15));
        Ui.styleSecondary(btnModifica);
        JButton btnElimina = new JButton("Elimina", Ui.icon(Ui.IconName.DELETE, Ui.DANGER, 15));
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
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(40);
        table.setShowGrid(false);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(Ui.ACCENT_SOFT);
        table.setSelectionForeground(Ui.TEXT);
        table.setForeground(Ui.TEXT);
        table.setFont(Ui.uiFont(12.5f));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 40));
        table.getTableHeader().setFont(Ui.uiFontBold(11f));
        table.getTableHeader().setForeground(Ui.MUTED);
        table.getTableHeader().setBackground(Ui.CANVAS_TOP);
        table.getTableHeader().setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER));
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable source, Object value, boolean selected,
                                                           boolean focused, int row, int column) {
                super.getTableCellRendererComponent(source, value, selected, focused, row, column);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                if (selected) {
                    setBackground(source.getSelectionBackground());
                    setForeground(source.getSelectionForeground());
                } else {
                    setBackground(row % 2 == 0 ? Color.WHITE : Ui.CANVAS_TOP);
                    setForeground(Ui.TEXT);
                }
                return this;
            }
        });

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
        scroll.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER),
                BorderFactory.createEmptyBorder(0, 0, 0, 0)));
        scroll.getViewport().setBackground(Color.WHITE);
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
        searchDebounce = new Timer(220, e -> applyFilter());
        searchDebounce.setRepeats(false);
        txtCerca.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { searchDebounce.restart(); }
            @Override public void removeUpdate(DocumentEvent e) { searchDebounce.restart(); }
            @Override public void changedUpdate(DocumentEvent e) { searchDebounce.restart(); }
        });
    }

    /** Permette alle sottoclassi di aggiungere pulsanti alla barra strumenti. */
    protected void addExtraButtons(JToolBar bar) {
    }

    /** Ricarica i dati da DB fuori dall'EDT, poi aggiorna la tabella. */
    public final void refresh() {
        int generation = loadGeneration.incrementAndGet();
        if (activeLoad != null && !activeLoad.isDone()) activeLoad.cancel(true);
        activeLoad = new SwingWorker<List<T>, Void>() {
            @Override
            protected List<T> doInBackground() {
                return load();
            }

            @Override
            protected void done() {
                if (generation != loadGeneration.get()) return;
                try {
                    items = get();
                    applyFilter();
                } catch (java.util.concurrent.CancellationException ignored) {
                    // refresh sostituito da uno più recente
                } catch (Exception e) {
                    Ui.error(CrudPanel.this, "Impossibile aggiornare l'elenco: "
                            + (e.getCause() != null ? e.getCause().getMessage() : e.getMessage()));
                }
            }
        };
        activeLoad.execute();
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
