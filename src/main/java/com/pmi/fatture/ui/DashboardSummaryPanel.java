package com.pmi.fatture.ui;

import com.pmi.fatture.db.DashboardDao;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

final class DashboardSummaryPanel extends JPanel {
    private final JLabel billed = valueLabel();
    private final JLabel collected = valueLabel();
    private final JLabel outstanding = valueLabel();
    private final JLabel vatCollected = valueLabel();
    private final JLabel pendingOrders = valueLabel();
    private final JLabel expiringQuotes = valueLabel();
    private final JLabel unbilledDeliveryNotes = valueLabel();
    private final AtomicInteger refreshGeneration = new AtomicInteger();

    DashboardSummaryPanel() {
        setLayout(new BorderLayout(0, 20));
        setBorder(new EmptyBorder(22, 26, 24, 26));
        setBackground(Ui.CANVAS);

        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Riepilogo operativo");
        title.setForeground(Ui.TEXT);
        title.setFont(Ui.uiFontBold(18f));
        JLabel subtitle = new JLabel("Indicatori aggiornati in base ai documenti registrati.");
        subtitle.setForeground(Ui.MUTED);
        subtitle.setFont(Ui.uiFont(12.5f));
        heading.add(title);
        heading.add(Box.createVerticalStrut(4));
        heading.add(subtitle);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        add(heading, BorderLayout.NORTH);

        JPanel cards = new JPanel(new GridLayout(2, 4, 14, 14));
        cards.setOpaque(false);
        cards.add(Ui.metricCard("Fatturato del mese", billed, "Al netto delle note di credito", Ui.ACCENT));
        cards.add(Ui.metricCard("Incassato nel mese", collected, "Pagamenti registrati nel mese", Ui.SUCCESS));
        cards.add(Ui.metricCard("Da incassare", outstanding, "Fatture ancora emesse", Ui.WARNING));
        cards.add(Ui.metricCard("IVA su vendite incassate", vatCollected, "Al netto delle note di credito",
                new Color(14, 116, 144)));
        cards.add(Ui.metricCard("Ordini in attesa", pendingOrders, "Ordini di acquisto non evasi",
                new Color(37, 99, 235)));
        cards.add(Ui.metricCard("Preventivi in scadenza", expiringQuotes, "Scadono entro i prossimi 30 giorni",
                new Color(194, 120, 3)));
        cards.add(Ui.metricCard("DDT da fatturare", unbilledDeliveryNotes, "Documenti di vendita senza fattura",
                Ui.DANGER));
        cards.add(noteCard());
        add(cards, BorderLayout.CENTER);

        refresh();
    }

    void refresh() {
        int generation = refreshGeneration.incrementAndGet();
        new SwingWorker<DashboardDao.Summary, Void>() {
            @Override
            protected DashboardDao.Summary doInBackground() {
                return DashboardDao.summary(LocalDate.now());
            }

            @Override
            protected void done() {
                if (generation != refreshGeneration.get()) return;
                try {
                    DashboardDao.Summary summary = get();
                    billed.setText(Ui.eur(summary.fatturatoMese()));
                    collected.setText(Ui.eur(summary.incassatoMese()));
                    outstanding.setText(Ui.eur(summary.daIncassare()));
                    vatCollected.setText(Ui.eur(summary.ivaIncassata()));
                    pendingOrders.setText(Integer.toString(summary.ordiniInAttesa()));
                    expiringQuotes.setText(Integer.toString(summary.preventiviInScadenza()));
                    unbilledDeliveryNotes.setText(Integer.toString(summary.ddtDaFatturare()));
                } catch (Exception ex) {
                    for (JLabel label : new JLabel[]{billed, collected, outstanding, vatCollected,
                            pendingOrders, expiringQuotes, unbilledDeliveryNotes}) {
                        label.setText("Errore");
                    }
                    Ui.error(DashboardSummaryPanel.this, "Impossibile aggiornare il riepilogo: "
                            + (ex.getCause() != null ? ex.getCause().getMessage() : ex.getMessage()));
                }
            }
        }.execute();
    }

    private JPanel noteCard() {
        JPanel card = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Ui.CANVAS_TOP);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g2.setColor(Ui.BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(16, 18, 16, 18));
        JTextArea note = new JTextArea(
                "IVA calcolata sulle fatture di vendita pagate nel mese. "
                        + "Versamenti fiscali e IVA sugli acquisti non sono registrati.");
        note.setEditable(false);
        note.setFocusable(false);
        note.setLineWrap(true);
        note.setWrapStyleWord(true);
        note.setOpaque(false);
        note.setForeground(Ui.MUTED);
        note.setFont(Ui.uiFont(11.5f));
        card.add(note, BorderLayout.CENTER);
        return card;
    }

    private static JLabel valueLabel() {
        JLabel label = new JLabel("—");
        label.setForeground(Ui.TEXT);
        label.setFont(Ui.uiFontBold(22f));
        return label;
    }
}
