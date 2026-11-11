package com.pmi.fatture.ui;

import com.pmi.fatture.db.DashboardDao;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

final class DashboardSummaryPanel extends JPanel {
    private static final int CARD_HEIGHT = 128;
    private static final int SHORT_WINDOW_HEIGHT = 650;
    private final JLabel billed = valueLabel();
    private final JLabel collected = valueLabel();
    private final JLabel outstanding = valueLabel();
    private final JLabel vatCollected = valueLabel();
    private final JLabel pendingOrders = valueLabel();
    private final JLabel expiringQuotes = valueLabel();
    private final JLabel unbilledDeliveryNotes = valueLabel();
    private final AtomicLong refreshGeneration = new AtomicLong();
    private final JPanel cards = new JPanel();
    private final JPanel header = new JPanel(new GridBagLayout());
    private final JPanel titles = new JPanel();
    private final JButton importButton = new JButton("Importa DB");
    private final List<JComponent> kpiCards;
    private final JComponent note;
    private final DashboardContent content = new DashboardContent();
    private int responsiveColumns = 2;
    private int renderedColumns = -1;

    DashboardSummaryPanel(Runnable openImport) {
        setLayout(new BorderLayout());
        setBorder(null);
        setBackground(Ui.CANVAS);

        header.setOpaque(false);
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Riepilogo operativo");
        title.setForeground(Ui.TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        JLabel subtitle = new JLabel("Indicatori aggiornati in base ai documenti registrati.");
        subtitle.setForeground(Ui.MUTED);
        subtitle.setFont(subtitle.getFont().deriveFont(12f));
        titles.add(title);
        titles.add(Box.createVerticalStrut(4));
        titles.add(subtitle);
        Ui.stylePrimary(importButton);
        importButton.addActionListener(event -> openImport.run());
        rebuildHeader(900);

        cards.setOpaque(false);
        cards.setLayout(new BoxLayout(cards, BoxLayout.Y_AXIS));
        cards.setBorder(new EmptyBorder(2, 0, 0, 0));
        kpiCards = List.of(
                card("Fatturato del mese", billed, "Al netto delle note di credito", Ui.ACCENT),
                card("Incassato nel mese", collected, "Pagamenti registrati nel mese", Ui.SUCCESS),
                card("Da incassare", outstanding, "Fatture ancora emesse", Ui.WARNING),
                card("IVA su vendite incassate", vatCollected, "Al netto delle note di credito", new Color(175, 82, 222)),
                card("Ordini in attesa", pendingOrders, "Ordini di acquisto non evasi", new Color(90, 200, 250)),
                card("Preventivi in scadenza", expiringQuotes, "Scadono entro i prossimi 30 giorni", new Color(255, 149, 0)),
                card("DDT da fatturare", unbilledDeliveryNotes, "Documenti di vendita senza fattura", Ui.DESTRUCTIVE));
        note = noteCard();
        content.setBorder(new EmptyBorder(20, 25, 22, 25));
        content.add(header, BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(0, 12));
        body.setOpaque(false);
        body.add(cards, BorderLayout.NORTH);
        body.add(note, BorderLayout.SOUTH);
        content.add(body, BorderLayout.CENTER);
        JScrollPane scroll = new JScrollPane(content,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(32);
        scroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                rebuildCards(scroll.getViewport().getWidth());
            }
        });
        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                scroll.setVerticalScrollBarPolicy(verticalScrollPolicy(getHeight()));
            }
        });
        scroll.setVerticalScrollBarPolicy(verticalScrollPolicy(getHeight()));
        add(scroll, BorderLayout.CENTER);
        rebuildCards(0);

        refresh();
    }

    static int columnsForWidth(int width) {
        if (width < 1000) return 1;
        if (width <= 1300) return 2;
        return 3;
    }

    static int verticalScrollPolicy(int height) {
        return height < SHORT_WINDOW_HEIGHT
                ? ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS
                : ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED;
    }

    void setResponsiveWidth(int width) {
        responsiveColumns = columnsForWidth(width);
        rebuildHeader(width);
        rebuildCards(content.getWidth() > 0 ? content.getWidth() : width);
    }

    private void rebuildHeader(int width) {
        header.removeAll();
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.insets = new Insets(0, 0, 0, 12);
        header.add(titles, constraints);
        constraints.gridx = 1;
        constraints.weightx = 0;
        constraints.fill = GridBagConstraints.NONE;
        constraints.anchor = GridBagConstraints.EAST;
        constraints.insets = new Insets(0, 0, 0, 0);
        if (width < 1000) {
            constraints.gridx = 0;
            constraints.gridy = 1;
            constraints.gridwidth = 2;
            constraints.anchor = GridBagConstraints.EAST;
            constraints.insets = new Insets(10, 0, 0, 0);
        }
        header.add(importButton, constraints);
        header.revalidate();
    }

    private void rebuildCards(int width) {
        int columns = responsiveColumns;
        if (columns == renderedColumns) return;
        renderedColumns = columns;

        cards.removeAll();
        for (int start = 0; start < kpiCards.size(); start += columns) {
            int count = Math.min(columns, kpiCards.size() - start);
            JPanel row = new JPanel(new GridLayout(1, columns, 12, 12));
            row.setOpaque(false);
            for (int index = 0; index < count; index++) row.add(kpiCards.get(start + index));
            for (int index = count; index < columns; index++) row.add(Box.createGlue());
            Dimension preferred = new Dimension(Math.max(0, width), CARD_HEIGHT);
            row.setPreferredSize(preferred);
            row.setMinimumSize(new Dimension(0, CARD_HEIGHT));
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, CARD_HEIGHT));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            cards.add(row);
            if (start + count < kpiCards.size()) cards.add(Box.createVerticalStrut(12));
        }
        cards.revalidate();
        cards.repaint();
    }

    void refresh() {
        long generation = refreshGeneration.incrementAndGet();
        LocalDate today = LocalDate.now();
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                DashboardDao.Summary summary = DashboardDao.summary(today);
                SwingUtilities.invokeLater(() -> {
                    if (generation == refreshGeneration.get()) apply(summary);
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    if (generation == refreshGeneration.get()) showError(ex);
                });
            }
        });
    }

    private void apply(DashboardDao.Summary summary) {
            billed.setText(Ui.eur(summary.fatturatoMese()));
            collected.setText(Ui.eur(summary.incassatoMese()));
            outstanding.setText(Ui.eur(summary.daIncassare()));
            vatCollected.setText(Ui.eur(summary.ivaIncassata()));
            pendingOrders.setText(Integer.toString(summary.ordiniInAttesa()));
            expiringQuotes.setText(Integer.toString(summary.preventiviInScadenza()));
            unbilledDeliveryNotes.setText(Integer.toString(summary.ddtDaFatturare()));
    }

    private void showError(RuntimeException ex) {
        for (JLabel label : new JLabel[]{billed, collected, outstanding, vatCollected,
                pendingOrders, expiringQuotes, unbilledDeliveryNotes}) {
            label.setText("Errore");
        }
        Ui.error(this, "Impossibile aggiornare il riepilogo: " + ex.getMessage());
    }

    private static JPanel card(String title, JLabel value, String caption, Color accent) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.putClientProperty("JComponent.minimumWidth", 240);
        card.putClientProperty("FlatLaf.style", "arc: 10");
        card.setPreferredSize(new Dimension(280, CARD_HEIGHT));
        card.setMinimumSize(new Dimension(0, CARD_HEIGHT));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, CARD_HEIGHT));
        card.setBackground(Color.WHITE);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER),
                new EmptyBorder(16, 17, 15, 17)));
        JLabel heading = new JLabel(title);
        heading.setForeground(Ui.MUTED);
        heading.setFont(heading.getFont().deriveFont(12f));
        value.setForeground(accent);
        JLabel hint = new JLabel(caption);
        hint.setForeground(Ui.MUTED);
        hint.setFont(hint.getFont().deriveFont(10f));
        card.add(heading, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        card.add(hint, BorderLayout.SOUTH);
        return card;
    }

    private JPanel noteCard() {
        JPanel card = new JPanel(new BorderLayout());
        card.setPreferredSize(new Dimension(320, 68));
        card.setMinimumSize(new Dimension(0, 60));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 82));
        card.setBackground(new Color(242, 242, 247));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER),
                new EmptyBorder(14, 16, 14, 16)));
        JTextArea note = new JTextArea(
                "IVA calcolata sulle fatture di vendita pagate nel mese. "
                        + "Versamenti fiscali e IVA sugli acquisti non sono registrati.");
        note.setEditable(false);
        note.setFocusable(false);
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        note.setOpaque(false);
        note.setForeground(Ui.MUTED);
        note.setFont(note.getFont().deriveFont(11f));
        card.add(note, BorderLayout.CENTER);
        return card;
    }

    private static final class DashboardContent extends JPanel implements Scrollable {
        private DashboardContent() {
            super(new BorderLayout(0, 18));
            setOpaque(false);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return Math.max(24, (orientation == SwingConstants.HORIZONTAL ? visible.width : visible.height) - 24);
        }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private static JLabel valueLabel() {
        JLabel label = new JLabel("—");
        label.setForeground(Ui.TEXT);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 20f));
        return label;
    }
}
