package com.pmi.fatture.ui;

import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Set;

/**
 * Design system dell'interfaccia desktop.
 * Direzione visuale: inchiostro scuro + accento teal (finanza PMI), canvas caldo soft.
 */
public final class Ui {

    // Palette
    public static final Color ACCENT = new Color(13, 148, 136);          // teal-600
    public static final Color ACCENT_DARK = new Color(15, 118, 110);      // teal-700
    public static final Color ACCENT_SOFT = new Color(204, 251, 241);     // teal-100
    public static final Color TEXT = new Color(15, 23, 32);               // ink
    public static final Color MUTED = new Color(100, 116, 139);           // slate-500
    public static final Color CANVAS = new Color(241, 245, 249);          // slate-100
    public static final Color CANVAS_TOP = new Color(248, 250, 252);      // slate-50
    public static final Color SURFACE = Color.WHITE;
    public static final Color BORDER = new Color(226, 232, 240);          // slate-200
    public static final Color SIDEBAR = new Color(15, 28, 36);            // deep ink
    public static final Color SIDEBAR_MID = new Color(22, 42, 52);
    public static final Color SIDEBAR_EDGE = new Color(30, 58, 68);
    public static final Color DANGER = new Color(185, 28, 28);
    public static final Color SUCCESS = new Color(5, 150, 105);
    public static final Color WARNING = new Color(180, 120, 20);
    public static final NumberFormat EUR = NumberFormat.getCurrencyInstance(Locale.ITALY);

    public enum IconName {
        DASHBOARD, CLIENTS, PRODUCTS, INVOICES, SETTINGS,
        PLUS, EDIT, DELETE, PRINT, PDF, EMAIL, CHECK, SEARCH, DATABASE, BRAND, WAREHOUSE
    }

    private static Font uiFont;
    private static Font uiFontBold;

    private Ui() {
    }

    public static void applyTheme() {
        FlatLightLaf.setup();
        Font base = uiFont(13f);
        UIManager.put("defaultFont", base);
        UIManager.put("Component.accentColor", ACCENT);
        UIManager.put("Component.focusColor", new Color(94, 234, 212));
        UIManager.put("Component.borderColor", BORDER);
        UIManager.put("Button.arc", 12);
        UIManager.put("Button.minimumHeight", 36);
        UIManager.put("Component.arc", 10);
        UIManager.put("TextComponent.arc", 9);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.trackArc", 999);
        UIManager.put("ScrollBar.thumbWidth", 9);
        UIManager.put("Table.rowHeight", 40);
        UIManager.put("Table.showHorizontalLines", false);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.alternateRowColor", new Color(248, 250, 252));
        UIManager.put("Table.selectionBackground", ACCENT_SOFT);
        UIManager.put("Table.selectionForeground", TEXT);
        UIManager.put("TableHeader.background", CANVAS_TOP);
        UIManager.put("TableHeader.foreground", MUTED);
        UIManager.put("TabbedPane.showTabSeparators", false);
        UIManager.put("TabbedPane.selectedBackground", SURFACE);
        UIManager.put("ToolTip.background", TEXT);
        UIManager.put("ToolTip.foreground", Color.WHITE);
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
    }

    public static Font uiFont(float size) {
        if (uiFont == null) {
            String[] candidates = {
                    "IBM Plex Sans", "Source Sans 3", "Source Sans Pro", "Noto Sans",
                    "Ubuntu", "Cantarell", "DejaVu Sans", Font.SANS_SERIF
            };
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            java.util.Set<String> available = Set.of(ge.getAvailableFontFamilyNames());
            String chosen = Font.SANS_SERIF;
            for (String candidate : candidates) {
                if (available.contains(candidate)) {
                    chosen = candidate;
                    break;
                }
            }
            uiFont = new Font(chosen, Font.PLAIN, 13);
            uiFontBold = uiFont.deriveFont(Font.BOLD);
        }
        return uiFont.deriveFont(size);
    }

    public static Font uiFontBold(float size) {
        uiFont(13f);
        return uiFontBold.deriveFont(size);
    }

    public static Icon icon(IconName name, Color color, int size) {
        return new VectorIcon(name, color, size);
    }

    public static void stylePrimary(JButton button) {
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.setBackground(ACCENT);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setFont(uiFontBold(12.5f));
        button.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public static void styleSecondary(JButton button) {
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.setFocusPainted(false);
        button.setForeground(TEXT);
        button.setBackground(SURFACE);
        button.setFont(uiFont(12.5f));
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(7, 12, 7, 12)));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public static void styleDialog(JDialog dialog) {
        dialog.getContentPane().setBackground(SURFACE);
        dialog.getRootPane().putClientProperty("JRootPane.borderColor", BORDER);
    }

    /** Contenitore superficie con bordo soft e angoli via padding. */
    public static JPanel surfacePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(SURFACE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER),
                new EmptyBorder(0, 0, 0, 0)));
        return panel;
    }

    public static JPanel metricCard(String title, JLabel value, String caption, Color accent) {
        JPanel card = new JPanel(new BorderLayout(0, 10)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(SURFACE);
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g2.setColor(BORDER);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                g2.setColor(accent);
                g2.fillRoundRect(0, 0, 5, getHeight() - 1, 8, 8);
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(18, 20, 16, 18));
        JLabel heading = new JLabel(title);
        heading.setForeground(MUTED);
        heading.setFont(uiFont(12f));
        value.setForeground(TEXT);
        value.setFont(uiFontBold(22f));
        JLabel hint = new JLabel(caption);
        hint.setForeground(MUTED);
        hint.setFont(uiFont(10.5f));
        card.add(heading, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        card.add(hint, BorderLayout.SOUTH);
        return card;
    }

    public static String eur(BigDecimal v) {
        return EUR.format(v == null ? BigDecimal.ZERO : v);
    }

    /** Interpreta un numero scritto con virgola o punto decimale (formato italiano). */
    public static BigDecimal bd(String s) {
        if (s == null || s.isBlank()) return BigDecimal.ZERO;
        s = s.trim();
        boolean virgola = s.contains(","), punto = s.contains(".");
        if (virgola && punto) s = s.replace(".", "").replace(",", ".");
        else if (virgola) s = s.replace(",", ".");
        return new BigDecimal(s);
    }

    public static void rigaForm(GridBagConstraints gbc, JPanel p, int riga, String etichetta, JComponent campo) {
        gbc.gridx = 0; gbc.gridy = riga; gbc.weightx = 0; gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.WEST; gbc.insets = new Insets(6, 4, 6, 10);
        JLabel label = new JLabel(etichetta);
        label.setFont(uiFont(12.5f));
        label.setForeground(MUTED);
        p.add(label, gbc);
        gbc.gridx = 1; gbc.weightx = 1; gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(6, 4, 6, 4);
        p.add(campo, gbc);
    }

    public static void info(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Informazione", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void error(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Errore", JOptionPane.ERROR_MESSAGE);
    }

    public static boolean conferma(Component parent, String msg) {
        return JOptionPane.showConfirmDialog(parent, msg, "Conferma",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private static final class VectorIcon implements Icon {
        private final IconName name;
        private final Color color;
        private final int size;

        private VectorIcon(IconName name, Color color, int size) {
            this.name = name;
            this.color = color;
            this.size = size;
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.translate(x, y);
            g.scale(size / 24d, size / 24d);
            g.setColor(color);
            g.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            switch (name) {
                case DASHBOARD -> {
                    g.drawRoundRect(3, 3, 8, 8, 2, 2);
                    g.drawRoundRect(13, 3, 8, 5, 2, 2);
                    g.drawRoundRect(13, 10, 8, 11, 2, 2);
                    g.drawRoundRect(3, 13, 8, 8, 2, 2);
                }
                case CLIENTS -> {
                    g.draw(new Ellipse2D.Double(8, 3, 8, 8));
                    g.draw(new Ellipse2D.Double(2, 6, 6, 6));
                    g.draw(new Ellipse2D.Double(16, 6, 6, 6));
                    g.draw(new RoundRectangle2D.Double(5, 13, 14, 8, 4, 4));
                    g.drawArc(0, 14, 9, 7, 180, 150);
                    g.drawArc(15, 14, 9, 7, 210, 150);
                }
                case PRODUCTS, WAREHOUSE -> {
                    Path2D box = new Path2D.Double();
                    box.moveTo(12, 2.5); box.lineTo(21, 7); box.lineTo(21, 17);
                    box.lineTo(12, 21.5); box.lineTo(3, 17); box.lineTo(3, 7); box.closePath();
                    g.draw(box);
                    g.drawLine(3, 7, 12, 12);
                    g.drawLine(21, 7, 12, 12);
                    g.drawLine(12, 12, 12, 21);
                    if (name == IconName.WAREHOUSE) {
                        g.drawLine(8, 15, 16, 15);
                        g.drawLine(8, 18, 14, 18);
                    } else {
                        g.drawLine(7, 5, 17, 9);
                    }
                }
                case INVOICES, PDF -> {
                    g.drawRoundRect(5, 3, 14, 19, 2, 2);
                    g.drawLine(8, 8, 16, 8);
                    g.drawLine(8, 12, 16, 12);
                    g.drawLine(8, 16, name == IconName.PDF ? 12 : 16, 16);
                    if (name == IconName.PDF) {
                        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 5));
                        g.drawString("PDF", 12, 20);
                    }
                }
                case SETTINGS -> {
                    g.draw(new Ellipse2D.Double(8, 8, 8, 8));
                    g.draw(new Ellipse2D.Double(10.5, 10.5, 3, 3));
                    for (int i = 0; i < 8; i++) {
                        g.rotate(Math.PI / 4, 12, 12);
                        g.drawLine(12, 3, 12, 6);
                        g.drawLine(12, 18, 12, 21);
                    }
                }
                case PLUS -> {
                    g.drawLine(12, 5, 12, 19);
                    g.drawLine(5, 12, 19, 12);
                }
                case EDIT -> {
                    g.drawLine(4, 17, 3, 21);
                    g.drawLine(3, 21, 7, 20);
                    g.drawLine(6, 18, 17, 7);
                    g.drawLine(9, 21, 20, 10);
                    g.drawLine(15, 5, 18, 8);
                    g.drawLine(17, 3, 21, 7);
                }
                case DELETE -> {
                    g.drawLine(4, 6, 20, 6);
                    g.drawLine(9, 3, 15, 3);
                    g.drawRoundRect(6, 7, 12, 14, 2, 2);
                    g.drawLine(10, 10, 10, 17);
                    g.drawLine(14, 10, 14, 17);
                }
                case PRINT -> {
                    g.drawRoundRect(6, 3, 12, 6, 1, 1);
                    g.drawRoundRect(3, 8, 18, 9, 2, 2);
                    g.drawRoundRect(6, 14, 12, 7, 1, 1);
                    g.drawLine(8, 17, 16, 17);
                    g.fill(new Ellipse2D.Double(17, 10, 2, 2));
                }
                case EMAIL -> {
                    g.drawRoundRect(3, 5, 18, 14, 2, 2);
                    g.drawLine(4, 7, 12, 13);
                    g.drawLine(20, 7, 12, 13);
                }
                case CHECK -> {
                    Path2D check = new Path2D.Double();
                    check.moveTo(4, 12.5); check.lineTo(9.5, 18); check.lineTo(20, 6);
                    g.draw(check);
                }
                case SEARCH -> {
                    g.draw(new Ellipse2D.Double(3, 3, 13, 13));
                    g.drawLine(13, 13, 21, 21);
                }
                case DATABASE -> {
                    g.drawOval(4, 3, 16, 6);
                    g.drawArc(4, 6, 16, 6, 0, -180);
                    g.drawArc(4, 12, 16, 6, 0, -180);
                    g.drawArc(4, 17, 16, 5, 180, 180);
                    g.drawLine(4, 6, 4, 19);
                    g.drawLine(20, 6, 20, 19);
                }
                case BRAND -> {
                    g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.drawRoundRect(4, 3, 16, 19, 3, 3);
                    g.drawLine(8, 8, 16, 8);
                    g.drawLine(8, 12, 16, 12);
                    g.drawLine(8, 16, 13, 16);
                    g.drawLine(16, 22, 20, 18);
                }
            }
            g.dispose();
        }
    }
}
