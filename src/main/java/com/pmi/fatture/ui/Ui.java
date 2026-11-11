package com.pmi.fatture.ui;

import com.formdev.flatlaf.themes.FlatMacLightLaf;

import javax.swing.*;
import javax.swing.plaf.FontUIResource;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.BasicStroke;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/** Utility comuni per l'interfaccia. */
public final class Ui {

    /** systemBlue, etichette e sfondi di macOS (modalità chiara). */
    public static final Color ACCENT = new Color(0, 122, 255);
    public static final Color ACCENT_DARK = new Color(0, 99, 214);
    public static final Color TEXT = new Color(29, 29, 31);
    public static final Color MUTED = new Color(110, 110, 115);
    public static final Color CANVAS = new Color(246, 246, 246);
    public static final Color BORDER = new Color(210, 210, 215);
    public static final Color SEPARATOR = new Color(229, 229, 234);
    public static final Color SIDEBAR = new Color(236, 236, 240);
    public static final Color SIDEBAR_HOVER = new Color(226, 226, 231);
    public static final Color CONTROL = new Color(232, 232, 237);
    public static final Color DESTRUCTIVE = new Color(255, 59, 48);
    public static final Color SUCCESS = new Color(36, 138, 61);
    public static final Color WARNING = new Color(196, 112, 0);
    private static final ThreadLocal<NumberFormat> EUR = ThreadLocal.withInitial(
            () -> NumberFormat.getCurrencyInstance(Locale.ITALY));

    public enum IconName {
        DASHBOARD, REPORT, CLIENTS, SUPPLIERS, PRODUCTS, INVOICES, PURCHASES, VAT,
        TRANSPORT, QUOTES, IMPORT, SETTINGS,
        PLUS, EDIT, DELETE, PRINT, PDF, EMAIL, CHECK, SEARCH, DATABASE, BRAND
    }

    private Ui() {
    }

    public static Icon icon(IconName name, Color color, int size) {
        return new VectorIcon(name, color, size);
    }

    /** Applica il tema FlatLaf macOS e i token di sistema a tutta l'interfaccia Swing. */
    public static void installLookAndFeel() {
        System.setProperty("apple.laf.useScreenMenuBar", "true");
        System.setProperty("apple.awt.application.name", "Fatture PMI");
        System.setProperty("apple.awt.application.appearance", "system");
        System.setProperty("flatlaf.useWindowDecorations", "false");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        FlatMacLightLaf.setup();

        FontUIResource font = new FontUIResource(systemUiFont(13f));
        UIManager.put("defaultFont", font);
        UIManager.put("Component.accentColor", ACCENT);
        UIManager.put("Component.focusColor", new Color(0, 122, 255, 80));
        UIManager.put("Component.borderColor", BORDER);
        UIManager.put("Component.arc", 6);
        UIManager.put("Component.focusWidth", 3);
        UIManager.put("Component.innerFocusWidth", 1);
        UIManager.put("Button.arc", 6);
        UIManager.put("Button.minimumHeight", 28);
        UIManager.put("Button.minimumWidth", 68);
        UIManager.put("Button.default.background", ACCENT);
        UIManager.put("Button.default.foreground", Color.WHITE);
        UIManager.put("TextComponent.arc", 6);
        UIManager.put("TextComponent.margin", new Insets(2, 6, 2, 6));
        UIManager.put("ComboBox.padding", new Insets(2, 8, 2, 8));
        UIManager.put("Panel.background", CANVAS);
        UIManager.put("ScrollBar.thumbArc", 999);
        UIManager.put("ScrollBar.width", 14);
        UIManager.put("ScrollBar.track", CANVAS);
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2));
        UIManager.put("Table.background", Color.WHITE);
        UIManager.put("Table.foreground", TEXT);
        UIManager.put("Table.rowHeight", 24);
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines", false);
        UIManager.put("Table.intercellSpacing", new Dimension(0, 0));
        UIManager.put("Table.gridColor", SEPARATOR);
        UIManager.put("Table.alternateRowColor", Color.WHITE);
        UIManager.put("Table.selectionBackground", ACCENT);
        UIManager.put("Table.selectionForeground", Color.WHITE);
        UIManager.put("Table.selectionInactiveBackground", new Color(196, 196, 201));
        UIManager.put("Table.selectionInactiveForeground", TEXT);
        UIManager.put("Table.cellMargins", new Insets(0, 10, 0, 10));
        UIManager.put("TableHeader.background", CANVAS);
        UIManager.put("TableHeader.foreground", MUTED);
        UIManager.put("TableHeader.separatorColor", BORDER);
        UIManager.put("TableHeader.bottomSeparatorColor", BORDER);
        UIManager.put("TableHeader.height", 28);
        UIManager.put("List.selectionBackground", ACCENT);
        UIManager.put("List.selectionForeground", Color.WHITE);
        UIManager.put("List.background", Color.WHITE);
        UIManager.put("Tree.selectionBackground", ACCENT);
        UIManager.put("Tree.selectionForeground", Color.WHITE);
        UIManager.put("TabbedPane.showTabSeparators", false);
        UIManager.put("TabbedPane.tabHeight", 28);
        UIManager.put("TabbedPane.selectedBackground", Color.WHITE);
        UIManager.put("TitledBorder.titleColor", MUTED);
        UIManager.put("SplitPane.dividerSize", 1);
        UIManager.put("Component.arrowType", "chevron");
    }

    public static void stylePrimary(JButton button) {
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.setBackground(ACCENT);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setFont(button.getFont().deriveFont(Font.BOLD, 13f));
        button.setBorder(BorderFactory.createEmptyBorder(4, 14, 4, 14));
    }

    public static void styleSecondary(JButton button) {
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.setForeground(TEXT);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    public static void styleList(JList<?> list) {
        list.setFixedCellHeight(28);
        list.setBackground(Color.WHITE);
        list.setForeground(TEXT);
        list.setSelectionBackground(ACCENT);
        list.setSelectionForeground(Color.WHITE);
        list.setFont(list.getFont().deriveFont(13f));
    }

    public static void styleSearch(JTextField field) {
        if (field.getClientProperty("JTextField.placeholderText") == null) {
            field.putClientProperty("JTextField.placeholderText", "Cerca");
        }
        field.putClientProperty("JComponent.roundRect", true);
        field.putClientProperty("JTextField.padding", new Insets(2, 10, 2, 10));
        field.setBackground(CONTROL);
        field.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
        Dimension preferred = field.getPreferredSize();
        field.setPreferredSize(new Dimension(Math.max(preferred.width, 180), 28));
    }

    /** Tabella in stile elenco macOS: intestazione grigia, riga 24 pt, selezione systemBlue. */
    public static void styleTable(JTable table) {
        table.setRowHeight(24);
        table.setShowGrid(false);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setGridColor(SEPARATOR);
        table.setIntercellSpacing(new Dimension(0, 0));
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(ACCENT);
        table.setSelectionForeground(Color.WHITE);
        table.setForeground(TEXT);
        table.setBackground(Color.WHITE);
        table.setFont(table.getFont().deriveFont(13f));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JTableHeader header = table.getTableHeader();
        if (header != null) {
            header.setReorderingAllowed(false);
            header.setPreferredSize(new Dimension(0, 28));
            header.setFont(header.getFont().deriveFont(Font.BOLD, 11f));
            header.setForeground(MUTED);
            header.setBackground(CANVAS);
            header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, BORDER));
        }
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable source, Object value, boolean selected,
                                                           boolean focused, int row, int column) {
                super.getTableCellRendererComponent(source, value, selected, focused, row, column);
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                styleOperationalCell(this, source, value, selected, row, column);
                return this;
            }
        });
    }

    public static void styleScroll(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createLineBorder(BORDER));
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.setBackground(Color.WHITE);
        scroll.getHorizontalScrollBar().setUnitIncrement(24);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
    }

    public static void styleDialog(JDialog dialog) {
        dialog.getContentPane().setBackground(Color.WHITE);
        dialog.getRootPane().putClientProperty("JRootPane.borderColor", BORDER);
    }

    public static String eur(BigDecimal v) {
        return EUR.get().format(v == null ? BigDecimal.ZERO : v);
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
        gbc.anchor = GridBagConstraints.WEST; gbc.insets = new Insets(4, 4, 4, 8);
        p.add(new JLabel(etichetta), gbc);
        gbc.gridx = 1; gbc.weightx = 1; gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 4, 4, 4);
        p.add(campo, gbc);
    }

    public static void configureResponsiveForm(JPanel form, String[] labels,
                                               JComponent[] fields, int columns) {
        if (labels.length != fields.length || fields.length == 0 || columns < 1) {
            throw new IllegalArgumentException("Etichette, campi e colonne del modulo non validi.");
        }
        form.removeAll();
        form.setLayout(new GridBagLayout());
        int fieldColumns = Math.min(columns, fields.length);
        for (int index = 0; index < fields.length; index++) {
            int row = index / fieldColumns;
            int column = index % fieldColumns;
            GridBagConstraints constraints = new GridBagConstraints();
            constraints.gridy = row;
            constraints.anchor = GridBagConstraints.WEST;
            constraints.insets = new Insets(5, 6, 5, 8);
            constraints.gridx = column * 2;
            constraints.weightx = 0;
            constraints.fill = GridBagConstraints.NONE;
            form.add(new JLabel(labels[index]), constraints);

            constraints.gridx++;
            constraints.weightx = 1;
            constraints.fill = GridBagConstraints.HORIZONTAL;
            constraints.insets = new Insets(5, 4, 5, 12);
            fields[index].putClientProperty("JComponent.minimumWidth", 120);
            form.add(fields[index], constraints);
        }
    }

    public static void info(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Informazione", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void error(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Errore", JOptionPane.ERROR_MESSAGE);
    }

    public static void styleOperationalCell(DefaultTableCellRenderer renderer, JTable table, Object value,
                                             boolean selected, int row, int column) {
        String text = value == null ? "" : value.toString();
        String header = table.getColumnName(column).toLowerCase(java.util.Locale.ROOT);
        boolean money = header.contains("totale") || header.contains("previsto")
                || header.contains("imponibile") || header.contains("importo") || header.contains("prezzo");
        renderer.setHorizontalAlignment(money ? SwingConstants.RIGHT : SwingConstants.LEADING);
        if (selected) {
            renderer.setBackground(ACCENT);
            renderer.setForeground(Color.WHITE);
            return;
        }
        renderer.setBackground(Color.WHITE);
        Color status = StatoOperativo.colore(text);
        renderer.setForeground(status == null ? TEXT : status);
    }

    private static Font systemUiFont(float size) {
        String[] families = {".AppleSystemUIFont", ".SF NS Text", "SF Pro Text", "Helvetica Neue"};
        for (String family : families) {
            Font font = new Font(family, Font.PLAIN, Math.round(size));
            if (family.startsWith(".") || font.getFamily().equalsIgnoreCase(family)) {
                return font.deriveFont(size);
            }
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, Math.round(size));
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
                case REPORT -> {
                    g.drawLine(4, 19, 8, 13);
                    g.drawLine(8, 13, 12, 16);
                    g.drawLine(12, 16, 20, 6);
                    g.drawLine(4, 21, 20, 21);
                }
                case SUPPLIERS -> {
                    g.drawRoundRect(3, 8, 18, 12, 2, 2);
                    g.drawLine(3, 12, 21, 12);
                    g.drawLine(8, 8, 8, 5);
                    g.drawLine(16, 8, 16, 5);
                    g.drawLine(6, 5, 18, 5);
                }
                case PURCHASES -> {
                    g.drawRoundRect(4, 7, 16, 13, 2, 2);
                    g.drawLine(4, 11, 20, 11);
                    g.drawLine(8, 7, 8, 4);
                    g.drawLine(16, 7, 16, 4);
                    g.drawLine(7, 4, 17, 4);
                }
                case VAT -> {
                    g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
                    g.drawString("%", 6, 18);
                }
                case TRANSPORT -> {
                    g.drawRoundRect(2, 8, 13, 8, 2, 2);
                    g.drawLine(15, 12, 21, 12);
                    g.draw(new Ellipse2D.Double(4, 15, 4, 4));
                    g.draw(new Ellipse2D.Double(14, 15, 4, 4));
                }
                case QUOTES -> {
                    g.drawRoundRect(5, 3, 14, 18, 2, 2);
                    g.drawLine(8, 8, 16, 8);
                    g.drawLine(8, 12, 14, 12);
                    g.drawLine(8, 16, 12, 16);
                }
                case IMPORT -> {
                    g.drawLine(12, 3, 12, 15);
                    g.drawLine(7, 11, 12, 16);
                    g.drawLine(17, 11, 12, 16);
                    g.drawLine(5, 20, 19, 20);
                }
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
                case PRODUCTS -> {
                    Path2D box = new Path2D.Double();
                    box.moveTo(12, 2.5); box.lineTo(21, 7); box.lineTo(21, 17);
                    box.lineTo(12, 21.5); box.lineTo(3, 17); box.lineTo(3, 7); box.closePath();
                    g.draw(box);
                    g.drawLine(3, 7, 12, 12);
                    g.drawLine(21, 7, 12, 12);
                    g.drawLine(12, 12, 12, 21);
                    g.drawLine(7, 5, 17, 9);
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
