package com.pmi.fatture.ui;

import com.pmi.fatture.config.AppConfig;
import com.pmi.fatture.config.AppRole;
import com.pmi.fatture.db.ImpostazioniDao;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainFrame extends JFrame {

    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final DashboardSummaryPanel dashboard = new DashboardSummaryPanel();
    private final DashboardPanel reportistica = new DashboardPanel();
    private final ClientiPanel clienti = new ClientiPanel();
    private final FornitoriPanel fornitori = new FornitoriPanel();
    private final AcquistiPanel acquisti = new AcquistiPanel();
    private final IvaPanel iva = new IvaPanel();
    private final ProdottiPanel prodotti = new ProdottiPanel();
    private final MagazzinoPanel magazzino = new MagazzinoPanel();
    private final FatturePanel fatture = new FatturePanel();
    private final DocumentiTrasportoPanel documentiTrasporto = new DocumentiTrasportoPanel();
    private final PreventiviOrdiniPanel preventiviOrdini = new PreventiviOrdiniPanel();
    private final DatabasePanel database = new DatabasePanel(() -> {
        dashboard.refresh();
        refreshBranding();
    });
    private final JLabel pageTitle = new JLabel("Panoramica");
    private final JLabel pageSubtitle = new JLabel("Riepilogo operativo dell'azienda.");
    private final JLabel licenseText = new JLabel();
    private final JLabel brandMark = new JLabel();
    private final JLabel brandName = new JLabel();
    private final Map<String, JButton> navigation = new LinkedHashMap<>();

    public MainFrame() {
        super("Fatture PMI");
        Image appIcon = new ImageIcon(MainFrame.class.getResource("/app-icon.png")).getImage();
        setIconImage(appIcon);
        if (Taskbar.isTaskbarSupported()
                && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
            Taskbar.getTaskbar().setIconImage(appIcon);
        }
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1000, 650));
        setSize(1240, 800);
        setLocationRelativeTo(null);
        getContentPane().setBackground(Ui.CANVAS);

        createMenu();
        createContent();
        add(createSidebar(), BorderLayout.WEST);
        add(createWorkspace(), BorderLayout.CENTER);
        add(createStatusBar(), BorderLayout.SOUTH);
        selectPage("Dashboard", "Panoramica");
    }

    private void createMenu() {
        JMenuBar menu = new JMenuBar();
        menu.setBackground(Ui.SURFACE);
        menu.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER));
        JMenu file = new JMenu("File");
        JMenuItem esci = new JMenuItem("Esci");
        esci.addActionListener(e -> dispose());
        file.add(esci);
        JMenu help = new JMenu("Aiuto");
        JMenuItem info = new JMenuItem("Informazioni su Fatture PMI");
        info.addActionListener(e -> Ui.info(this,
                "Fatture PMI v1.0.\n"
                        + "Java 25 • MySQL / H2\nLicenza: " + AppConfig.licenseKey()));
        help.add(info);
        menu.add(file);
        menu.add(help);
        setJMenuBar(menu);
    }

    private void createContent() {
        content.setBackground(Ui.CANVAS);
        content.add(dashboard, "Dashboard");
        content.add(reportistica, "Reportistica");
        content.add(clienti, "Clienti");
        content.add(fornitori, "Fornitori");
        content.add(acquisti, "Acquisti");
        content.add(iva, "IVA");
        content.add(prodotti, "Prodotti");
        content.add(magazzino, "Magazzino");
        content.add(fatture, "Fatture");
        content.add(documentiTrasporto, "DDT");
        content.add(preventiviOrdini, "PreventiviOrdini");
        content.add(database, "Database");
        content.add(new ImpostazioniPanel(this::refreshBranding), "Impostazioni");
    }

    private JPanel createSidebar() {
        JPanel sidebar = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                GradientPaint gp = new GradientPaint(0, 0, Ui.SIDEBAR, 0, getHeight(), Ui.SIDEBAR_MID);
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(Ui.SIDEBAR_EDGE);
                g2.fillRect(getWidth() - 1, 0, 1, getHeight());
                g2.dispose();
            }
        };
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setOpaque(false);
        sidebar.setBorder(new EmptyBorder(22, 12, 16, 12));
        sidebar.setPreferredSize(new Dimension(236, 0));

        JPanel brand = new JPanel(new BorderLayout(11, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setBorder(new EmptyBorder(2, 8, 22, 4));
        brand.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        brandMark.setIcon(Ui.icon(Ui.IconName.BRAND, new Color(94, 234, 212), 26));
        brandMark.setPreferredSize(new Dimension(34, 34));
        brandName.setForeground(Color.WHITE);
        brandName.setFont(Ui.uiFontBold(14f));
        refreshBranding();
        brand.add(brandMark, BorderLayout.WEST);
        brand.add(brandName, BorderLayout.CENTER);
        sidebar.add(brand);

        addSectionLabel(sidebar, "OPERATIVITÀ");
        addNavigation(sidebar, "Dashboard", "Panoramica", Ui.IconName.DASHBOARD);
        addNavigation(sidebar, "Reportistica", "Reportistica", Ui.IconName.DASHBOARD);
        addNavigation(sidebar, "Fatture", "Fatture", Ui.IconName.INVOICES);
        addNavigation(sidebar, "DDT", "DDT", Ui.IconName.INVOICES);
        addNavigation(sidebar, "PreventiviOrdini", "Preventivi / Ordini", Ui.IconName.INVOICES);

        sidebar.add(Box.createVerticalStrut(10));
        addSectionLabel(sidebar, "ANAGRAFICHE");
        addNavigation(sidebar, "Clienti", "Clienti", Ui.IconName.CLIENTS);
        addNavigation(sidebar, "Fornitori", "Fornitori", Ui.IconName.CLIENTS);
        addNavigation(sidebar, "Prodotti", "Prodotti e servizi", Ui.IconName.PRODUCTS);
        addNavigation(sidebar, "Magazzino", "Magazzino", Ui.IconName.WAREHOUSE);

        sidebar.add(Box.createVerticalStrut(10));
        addSectionLabel(sidebar, "FISCALITÀ");
        addNavigation(sidebar, "Acquisti", "Acquisti", Ui.IconName.INVOICES);
        addNavigation(sidebar, "IVA", "IVA e versamenti", Ui.IconName.INVOICES);

        Component spacer = Box.createVerticalGlue();
        sidebar.add(spacer);
        addNavigation(sidebar, "Impostazioni", "Impostazioni", Ui.IconName.SETTINGS);

        JButton dbBadge = new JButton();
        dbBadge.setLayout(new BorderLayout(9, 0));
        dbBadge.setOpaque(false);
        dbBadge.setContentAreaFilled(false);
        dbBadge.setFocusPainted(false);
        dbBadge.setBorderPainted(false);
        dbBadge.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        dbBadge.setBorder(new EmptyBorder(11, 11, 11, 8));
        dbBadge.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        dbBadge.setAlignmentX(Component.LEFT_ALIGNMENT);
        dbBadge.setToolTipText("Apri gestione database");
        dbBadge.addActionListener(event -> selectPage("Database", "Gestione database"));
        JLabel dbIcon = new JLabel(Ui.icon(Ui.IconName.DATABASE, new Color(94, 234, 212), 18));
        JLabel dbText = new JLabel("<html><b style='color:#E6FFFA'>DATABASE</b><br>"
                + "<span style='font-size:10px;color:#94A3B8'>"
                + escapeHtml(AppConfig.get("db.name", "fatturazione")) + "</span></html>");
        dbText.setFont(Ui.uiFont(11f));
        dbBadge.add(dbIcon, BorderLayout.WEST);
        dbBadge.add(dbText, BorderLayout.CENTER);
        dbBadge.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseEntered(java.awt.event.MouseEvent e) {
                dbBadge.repaint();
            }
        });
        JPanel dbWrap = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(255, 255, 255, 18));
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.setColor(new Color(94, 234, 212, 40));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
                g2.dispose();
            }
        };
        dbWrap.setOpaque(false);
        dbWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        dbWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        dbWrap.add(dbBadge, BorderLayout.CENTER);
        sidebar.add(Box.createVerticalStrut(14));
        sidebar.add(dbWrap);
        return sidebar;
    }

    private static void addSectionLabel(JPanel sidebar, String text) {
        JLabel section = new JLabel(text);
        section.setForeground(new Color(148, 163, 184));
        section.setFont(Ui.uiFontBold(9.5f));
        section.setBorder(new EmptyBorder(0, 12, 7, 0));
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        sidebar.add(section);
    }

    private void refreshBranding() {
        String companyName = ImpostazioniDao.get("azienda.ragione_sociale", "").trim();
        if (companyName.isBlank()) companyName = "Fatture PMI";
        brandName.setText("<html><body style='width:130px'><b>"
                + escapeHtml(companyName) + "</b></body></html>");
        brandName.setToolTipText(companyName);
        setTitle(companyName.equalsIgnoreCase("Fatture PMI")
                ? "Fatture PMI" : companyName + " — Fatture PMI");

        String configuredPath = ImpostazioniDao.get("documenti.logo_path", "").trim();
        if (configuredPath.isBlank()) {
            brandMark.setIcon(Ui.icon(Ui.IconName.BRAND, new Color(94, 234, 212), 26));
            brandMark.setToolTipText(null);
            return;
        }
        try {
            BufferedImage logo = javax.imageio.ImageIO.read(Path.of(configuredPath).toFile());
            if (logo == null) throw new java.io.IOException("Formato immagine non riconosciuto.");
            double scale = Math.min(32.0 / logo.getWidth(), 32.0 / logo.getHeight());
            int width = Math.max(1, (int) Math.round(logo.getWidth() * scale));
            int height = Math.max(1, (int) Math.round(logo.getHeight() * scale));
            brandMark.setIcon(new ImageIcon(logo.getScaledInstance(width, height, Image.SCALE_SMOOTH)));
            brandMark.setToolTipText("Logo aziendale");
        } catch (java.io.IOException | RuntimeException ex) {
            brandMark.setIcon(Ui.icon(Ui.IconName.BRAND, new Color(94, 234, 212), 26));
            brandMark.setToolTipText("Impossibile visualizzare il logo aziendale: " + ex.getMessage());
        }
    }

    private static String escapeHtml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private void addNavigation(JPanel sidebar, String key, String label, Ui.IconName iconName) {
        NavigationButton button = new NavigationButton(label,
                Ui.icon(iconName, new Color(148, 163, 184), 18));
        button.addActionListener(e -> {
            String title = switch (key) {
                case "Dashboard" -> "Panoramica";
                case "Reportistica" -> "Analisi fatture";
                case "Prodotti" -> "Prodotti e servizi";
                case "Magazzino" -> "Giacenze e movimenti";
                case "DDT" -> "Documenti di trasporto";
                case "PreventiviOrdini" -> "Preventivi / Ordini di acquisto";
                case "Acquisti" -> "Fatture fornitore e pagamenti";
                case "IVA" -> "Riepilogo IVA e versamenti";
                case "Database" -> "Gestione database";
                default -> key;
            };
            if ("Database".equals(key) && !AppRole.current().canManageDatabase()) {
                Ui.error(this, "Accesso al database riservato al ruolo ADMIN.");
                return;
            }
            if ("Impostazioni".equals(key) && !AppRole.current().canManageSettings()) {
                Ui.error(this, "Accesso alle impostazioni riservato al ruolo ADMIN.");
                return;
            }
            selectPage(key, title);
        });
        navigation.put(key, button);
        sidebar.add(button);
        sidebar.add(Box.createVerticalStrut(2));
    }

    private JPanel createWorkspace() {
        JPanel workspace = new JPanel(new BorderLayout(0, 0));
        workspace.setBackground(Ui.CANVAS);

        JPanel top = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                GradientPaint gp = new GradientPaint(0, 0, Ui.CANVAS_TOP, 0, getHeight(), Ui.SURFACE);
                g2.setPaint(gp);
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        top.setOpaque(false);
        top.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.BORDER),
                new EmptyBorder(16, 26, 14, 26)));
        pageTitle.setFont(Ui.uiFontBold(20f));
        pageTitle.setForeground(Ui.TEXT);
        pageSubtitle.setForeground(Ui.MUTED);
        pageSubtitle.setFont(Ui.uiFont(12f));
        JPanel pageHeading = new JPanel();
        pageHeading.setOpaque(false);
        pageHeading.setLayout(new BoxLayout(pageHeading, BoxLayout.Y_AXIS));
        pageHeading.add(pageTitle);
        pageHeading.add(Box.createVerticalStrut(3));
        pageHeading.add(pageSubtitle);

        JPanel heading = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        heading.setOpaque(false);
        heading.add(pageHeading);
        top.add(heading, BorderLayout.WEST);

        JPanel license = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        license.setOpaque(true);
        license.setBackground(Ui.ACCENT_SOFT);
        license.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(153, 246, 228)),
                BorderFactory.createEmptyBorder(3, 10, 3, 11)));
        JLabel dot = new JLabel("●");
        dot.setForeground(AppConfig.isActivated() ? Ui.SUCCESS : Ui.WARNING);
        licenseText.setText(licenzaLabel());
        licenseText.setFont(Ui.uiFont(12f));
        licenseText.setForeground(Ui.TEXT);
        license.add(dot);
        license.add(licenseText);
        top.add(license, BorderLayout.EAST);

        workspace.add(top, BorderLayout.NORTH);
        workspace.add(content, BorderLayout.CENTER);
        return workspace;
    }

    private JPanel createStatusBar() {
        JPanel status = new JPanel(new BorderLayout());
        status.setBackground(Ui.SURFACE);
        status.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.BORDER),
                new EmptyBorder(7, 18, 7, 18)));
        JLabel db = new JLabel(Ui.icon(Ui.IconName.DATABASE, Ui.MUTED, 14));
        db.setText("  " + AppConfig.get("db.host", "?") + ":"
                + AppConfig.get("db.port", "?") + "/" + AppConfig.get("db.name", "?"));
        db.setForeground(Ui.MUTED);
        db.setFont(Ui.uiFont(11f));
        JLabel role = new JLabel("Ruolo " + AppRole.current().name()
                + "  ·  " + AppConfig.get("db.name", "fatturazione"));
        role.setForeground(Ui.ACCENT_DARK);
        role.setFont(Ui.uiFont(11f));
        status.add(db, BorderLayout.WEST);
        status.add(role, BorderLayout.EAST);
        return status;
    }

    private void selectPage(String key, String title) {
        cards.show(content, key);
        pageTitle.setText(title);
        pageSubtitle.setText(switch (key) {
            case "Dashboard" -> "Riepilogo operativo dell'azienda.";
            case "Reportistica" -> "Andamento mensile e classifica clienti per fatturato e tempi d'incasso.";
            case "Clienti" -> "Anagrafiche, recapiti e dati fiscali dei clienti.";
            case "Fornitori" -> "Anagrafiche e documenti dei fornitori.";
            case "Acquisti" -> "Fatture fornitori, scadenze e stato dei pagamenti.";
            case "IVA" -> "Aliquote, nature IVA e versamenti manuali per periodo.";
            case "Prodotti" -> "Catalogo prodotti e servizi con prezzi aggiornati.";
            case "Magazzino" -> "Giacenze derivate da DDT di vendita e acquisto.";
            case "Fatture" -> "Emissioni, incassi, documenti e scadenze.";
            case "DDT" -> "Documenti di trasporto in acquisto e vendita.";
            case "PreventiviOrdini" -> "Preventivi di vendita e ordini di acquisto.";
            case "Impostazioni" -> "Dati aziendali, preferenze e configurazione email.";
            case "Database" -> "Importa un backup SQL o esporta una copia del database.";
            default -> "";
        });
        navigation.forEach((name, button) -> {
            boolean selected = name.equals(key);
            if (button instanceof NavigationButton navButton) navButton.setActive(selected);
            Ui.IconName iconName = switch (name) {
                case "Dashboard", "Reportistica" -> Ui.IconName.DASHBOARD;
                case "Clienti", "Fornitori" -> Ui.IconName.CLIENTS;
                case "Acquisti", "IVA", "Fatture", "DDT", "PreventiviOrdini" -> Ui.IconName.INVOICES;
                case "Prodotti" -> Ui.IconName.PRODUCTS;
                case "Magazzino" -> Ui.IconName.WAREHOUSE;
                case "Database" -> Ui.IconName.DATABASE;
                default -> Ui.IconName.SETTINGS;
            };
            button.setIcon(Ui.icon(iconName,
                    selected ? new Color(94, 234, 212) : new Color(148, 163, 184), 18));
        });
        if ("Dashboard".equals(key)) dashboard.refresh();
        else if ("Reportistica".equals(key)) reportistica.refresh();
        else if ("Clienti".equals(key)) clienti.refresh();
        else if ("Fornitori".equals(key)) fornitori.refresh();
        else if ("Acquisti".equals(key)) acquisti.refresh();
        else if ("IVA".equals(key)) iva.refresh();
        else if ("Prodotti".equals(key)) prodotti.refresh();
        else if ("Magazzino".equals(key)) magazzino.refresh();
        else if ("Fatture".equals(key)) fatture.refresh();
        else if ("DDT".equals(key)) documentiTrasporto.refresh();
        else if ("PreventiviOrdini".equals(key)) preventiviOrdini.refresh();
    }

    private static String licenzaLabel() {
        if (!AppConfig.isActivated()) return "Licenza non attiva";
        return AppConfig.licenseKey().startsWith("DEMO-") ? "Modalità dimostrativa" : "Licenza attiva";
    }

    private static final class NavigationButton extends JButton {
        private static final Color NORMAL = new Color(0, 0, 0, 0);
        private static final Color HOVER = new Color(255, 255, 255, 22);
        private static final Color ACTIVE = new Color(13, 148, 136, 55);
        private boolean active;
        private boolean hovered;
        private Timer animation;
        private Color paintBg = NORMAL;

        private NavigationButton(String label, Icon icon) {
            super(label, icon);
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(12);
            setFont(Ui.uiFont(13f));
            setForeground(new Color(203, 213, 225));
            setBackground(NORMAL);
            setFocusPainted(false);
            setBorderPainted(false);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorder(BorderFactory.createEmptyBorder(9, 12, 9, 12));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseEntered(java.awt.event.MouseEvent event) {
                    hovered = true;
                    animateBackground();
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent event) {
                    hovered = false;
                    animateBackground();
                }
            });
        }

        private void setActive(boolean active) {
            this.active = active;
            setForeground(active ? Color.WHITE : new Color(203, 213, 225));
            setFont(active ? Ui.uiFontBold(13f) : Ui.uiFont(13f));
            getAccessibleContext().setAccessibleDescription(active ? "Sezione selezionata" : "");
            animateBackground();
        }

        private void animateBackground() {
            if (animation != null && animation.isRunning()) animation.stop();
            Color start = paintBg;
            Color target = active ? ACTIVE : hovered ? HOVER : NORMAL;
            if (start.equals(target)) {
                repaint();
                return;
            }
            long started = System.nanoTime();
            int durationMs = 140;
            animation = new Timer(15, event -> {
                float progress = Math.min(1f, (System.nanoTime() - started) / (durationMs * 1_000_000f));
                float eased = progress * progress * (3f - 2f * progress);
                paintBg = blend(start, target, eased);
                repaint();
                if (progress >= 1f) ((Timer) event.getSource()).stop();
            });
            animation.start();
        }

        private static Color blend(Color from, Color to, float amount) {
            int a = Math.round(from.getAlpha() + (to.getAlpha() - from.getAlpha()) * amount);
            return new Color(
                    Math.round(from.getRed() + (to.getRed() - from.getRed()) * amount),
                    Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * amount),
                    Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * amount),
                    a);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(paintBg);
            g.fillRoundRect(2, 1, getWidth() - 4, getHeight() - 2, 10, 10);
            if (active) {
                g.setColor(new Color(45, 212, 191));
                g.fillRoundRect(2, 8, 3, getHeight() - 16, 3, 3);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
