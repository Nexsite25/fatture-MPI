package com.pmi.fatture.ui;

import com.pmi.fatture.config.AppConfig;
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
    private final JPanel contentViewport = new JPanel(new GridBagLayout());
    private final DashboardSummaryPanel dashboard =
            new DashboardSummaryPanel(() -> selectPage("ImportaDB", "Importa DB"));
    private final DashboardPanel reportistica = new DashboardPanel();
    private final ClientiPanel clienti = new ClientiPanel();
    private final FornitoriPanel fornitori = new FornitoriPanel();
    private final AcquistiPanel acquisti = new AcquistiPanel();
    private final IvaPanel iva = new IvaPanel();
    private final ProdottiPanel prodotti = new ProdottiPanel();
    private final FatturePanel fatture = new FatturePanel();
    private final DocumentiTrasportoPanel documentiTrasporto = new DocumentiTrasportoPanel();
    private final PreventiviOrdiniPanel preventiviOrdini = new PreventiviOrdiniPanel();
    private final ServerPanel serverPanel = new ServerPanel(this::afterServerSwitch);
    private final PannelloImportazione importPanel = new PannelloImportazione(this::afterImport);
    private final JLabel pageTitle = new JLabel("Panoramica");
    private final JLabel pageSubtitle = new JLabel("Riepilogo operativo dell'azienda.");
    private final JLabel licenseText = new JLabel();
    private final JLabel brandMark = new CircularBrandMark();
    private final JLabel brandName = new JLabel();
    private final JLabel dbBadgeText = new JLabel();
    private final JLabel dbConnectionText = new JLabel();
    private final JLabel activeServerStatus = new JLabel();
    private final Map<String, JButton> navigation = new LinkedHashMap<>();
    private final Map<String, String> navigationLabels = new LinkedHashMap<>();
    private JPanel sidebar;
    private JPanel navigationItems;
    private JScrollPane navigationScroll;
    private JPanel brand;
    private JLabel sectionLabel;
    private JPanel dbBadge;
    private JLabel dbIcon;
    private String currentPageKey = "Dashboard";

    public MainFrame() {
        super("Fatture PMI");
        Image appIcon = new ImageIcon(MainFrame.class.getResource("/app-icon.png")).getImage();
        setIconImage(appIcon);
        if (Taskbar.isTaskbarSupported()
                && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) {
            Taskbar.getTaskbar().setIconImage(appIcon);
        }

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(760, 520));
        Rectangle usableBounds = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getMaximumWindowBounds();
        setSize(Math.min(1220, usableBounds.width), Math.min(790, usableBounds.height));
        setLocationRelativeTo(null);
        getContentPane().setBackground(Ui.CANVAS);

        createMenu();
        createContent();
        sidebar = createSidebar();
        add(sidebar, BorderLayout.WEST);
        add(createWorkspace(), BorderLayout.CENTER);
        add(createStatusBar(), BorderLayout.SOUTH);
        selectPage("Dashboard", "Panoramica");
        ResponsiveController responsiveController =
                new ResponsiveController(this, this::applyResponsiveBreakpoint, dashboard::setResponsiveWidth);
        addComponentListener(responsiveController);
    }

    private void createMenu() {
        JMenuBar menu = new JMenuBar();
        JMenu file = new JMenu("File");
        JMenuItem esci = new JMenuItem("Esci");
        esci.addActionListener(e -> dispose());
        file.add(esci);
        JMenu help = new JMenu("Aiuto");
        JMenuItem guida = new JMenuItem("Come si usa");
        guida.addActionListener(e -> new GuidaDialog(this).setVisible(true));
        JMenuItem info = new JMenuItem("Informazioni su Fatture PMI");
        info.addActionListener(e -> Ui.info(this,
                "Fatture PMI v1.0.\n"
                        + "Java 25 • MySQL\nLicenza: " + AppConfig.licenseKey()));
        help.add(guida);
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
        content.add(fatture, "Fatture");
        content.add(documentiTrasporto, "DDT");
        content.add(preventiviOrdini, "PreventiviOrdini");
        content.add(serverPanel, "Server");
        content.add(importPanel, "ImportaDB");
        content.add(new ImpostazioniPanel(this::refreshBranding), "Impostazioni");
    }

    private JPanel createSidebar() {
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BorderLayout());
        sidebar.setBackground(Ui.SIDEBAR);
        sidebar.setBorder(new EmptyBorder(16, 10, 12, 10));
        sidebar.setPreferredSize(new Dimension(232, 0));

        navigationItems = new JPanel();
        navigationItems.setLayout(new BoxLayout(navigationItems, BoxLayout.Y_AXIS));
        navigationItems.setBackground(Ui.SIDEBAR);

        brand = new JPanel(new BorderLayout(11, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setBorder(new EmptyBorder(0, 7, 28, 4));
        brandMark.setIcon(Ui.icon(Ui.IconName.BRAND, Ui.TEXT, 18));
        brandMark.setPreferredSize(new Dimension(32, 32));
        brandName.setForeground(Ui.TEXT);
        brandName.setFont(brandName.getFont().deriveFont(Font.BOLD, 13f));
        refreshBranding();
        brand.add(brandMark, BorderLayout.WEST);
        brand.add(brandName, BorderLayout.CENTER);
        navigationItems.add(brand);

        sectionLabel = new JLabel("GESTIONE");
        sectionLabel.setForeground(new Color(142, 142, 147));
        sectionLabel.setFont(sectionLabel.getFont().deriveFont(Font.BOLD, 11f));
        sectionLabel.setBorder(new EmptyBorder(0, 10, 9, 0));
        sectionLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        navigationItems.add(sectionLabel);

        addNavigation(navigationItems, "Dashboard", "Panoramica", Ui.IconName.DASHBOARD);
        addNavigation(navigationItems, "Reportistica", "Reportistica", Ui.IconName.REPORT);
        addNavigation(navigationItems, "Clienti", "Clienti", Ui.IconName.CLIENTS);
        addNavigation(navigationItems, "Fornitori", "Fornitori", Ui.IconName.SUPPLIERS);
        addNavigation(navigationItems, "Acquisti", "Acquisti", Ui.IconName.PURCHASES);
        addNavigation(navigationItems, "IVA", "IVA e versamenti", Ui.IconName.VAT);
        addNavigation(navigationItems, "Prodotti", "Prodotti e servizi", Ui.IconName.PRODUCTS);
        addNavigation(navigationItems, "Fatture", "Fatture", Ui.IconName.INVOICES);
        addNavigation(navigationItems, "DDT", "DDT", Ui.IconName.TRANSPORT);
        addNavigation(navigationItems, "PreventiviOrdini", "Preventivi / Ordini", Ui.IconName.QUOTES);
        addNavigation(navigationItems, "Server", "Server", Ui.IconName.DATABASE);
        addNavigation(navigationItems, "ImportaDB", "Importa DB", Ui.IconName.IMPORT);
        addNavigation(navigationItems, "Impostazioni", "Impostazioni", Ui.IconName.SETTINGS);
        navigationScroll = new JScrollPane(navigationItems,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        navigationScroll.setBorder(null);
        navigationScroll.setOpaque(false);
        navigationScroll.getViewport().setOpaque(false);
        navigationScroll.getViewport().setBackground(Ui.SIDEBAR);
        navigationScroll.getVerticalScrollBar().setUnitIncrement(36);
        navigationScroll.setWheelScrollingEnabled(false);
        navigationItems.addMouseWheelListener(this::scrollSidebarOrPage);
        sidebar.add(navigationScroll, BorderLayout.CENTER);

        dbBadge = new JPanel(new BorderLayout(9, 0));
        dbBadge.setOpaque(true);
        dbBadge.setBackground(Color.WHITE);
        dbBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER),
                new EmptyBorder(8, 10, 8, 8)));
        dbBadge.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        dbBadge.setPreferredSize(new Dimension(200, 54));
        dbIcon = new JLabel(Ui.icon(Ui.IconName.DATABASE, Ui.ACCENT, 16));
        dbBadgeText.setForeground(Ui.TEXT);
        dbBadgeText.setFont(dbBadgeText.getFont().deriveFont(11f));
        dbBadge.add(dbIcon, BorderLayout.WEST);
        dbBadge.add(dbBadgeText, BorderLayout.CENTER);
        JPanel badgeFooter = new JPanel(new BorderLayout());
        badgeFooter.setOpaque(false);
        badgeFooter.setBorder(new EmptyBorder(12, 0, 0, 0));
        badgeFooter.add(dbBadge, BorderLayout.CENTER);
        sidebar.add(badgeFooter, BorderLayout.SOUTH);
        updateServerLabels();
        return sidebar;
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
            brandMark.setIcon(Ui.icon(Ui.IconName.BRAND, Ui.TEXT, 18));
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
            brandMark.setIcon(Ui.icon(Ui.IconName.BRAND, Ui.TEXT, 18));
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
                Ui.icon(iconName, new Color(60, 60, 67), 16));
        button.addActionListener(e -> {
            String title = switch (key) {
                case "Dashboard" -> "Panoramica";
                case "Reportistica" -> "Analisi fatture";
                case "Prodotti" -> "Prodotti e servizi";
                case "DDT" -> "Documenti di trasporto";
                case "PreventiviOrdini" -> "Preventivi / Ordini di acquisto";
                case "Acquisti" -> "Fatture fornitore e pagamenti";
                case "Server" -> "Configurazione dei database aziendali";
                case "ImportaDB" -> "Importa anagrafiche e storico dati";
                case "IVA" -> "Riepilogo IVA e versamenti";
                default -> key;
            };
            selectPage(key, title);
        });
        navigation.put(key, button);
        navigationLabels.put(key, label);
        sidebar.add(button);
        sidebar.add(Box.createVerticalStrut(4));
    }

    private void applyResponsiveBreakpoint(ResponsiveController.Breakpoint breakpoint) {
        boolean compact = breakpoint == ResponsiveController.Breakpoint.COMPACT;
        sidebar.setPreferredSize(new Dimension(compact ? 72 : 232, 0));
        sidebar.setBorder(new EmptyBorder(0, compact ? 8 : 14, 0, compact ? 8 : 14));
        navigationScroll.setBorder(new EmptyBorder(24, 0, 0, 0));
        brand.setLayout(compact ? new BorderLayout() : new BorderLayout(11, 0));
        brand.setBorder(new EmptyBorder(0, compact ? 9 : 7, 28, compact ? 9 : 4));
        brandName.setVisible(!compact);
        brandMark.setPreferredSize(new Dimension(compact ? 36 : 32, compact ? 36 : 32));
        brandMark.setOpaque(compact);
        brandMark.setBackground(Ui.CONTROL);
        if (compact) {
            brand.add(brandMark, BorderLayout.CENTER);
        } else {
            brand.add(brandMark, BorderLayout.WEST);
            brand.add(brandName, BorderLayout.CENTER);
        }
        sectionLabel.setVisible(!compact);
        dbBadgeText.setVisible(!compact);
        dbBadge.setLayout(compact ? new BorderLayout() : new BorderLayout(9, 0));
        dbBadge.setBorder(compact
                ? new EmptyBorder(8, 0, 8, 0)
                : BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Ui.BORDER),
                        new EmptyBorder(8, 10, 8, 8)));
        dbBadge.setPreferredSize(new Dimension(compact ? 44 : 200, 54));
        if (compact) {
            dbBadge.remove(dbIcon);
            dbBadge.add(dbIcon, BorderLayout.CENTER);
            dbBadge.setToolTipText(dbBadgeText.getToolTipText());
        } else {
            dbBadge.remove(dbIcon);
            dbBadge.add(dbIcon, BorderLayout.WEST);
            dbBadge.add(dbBadgeText, BorderLayout.CENTER);
            dbBadge.setToolTipText(null);
        }
        navigation.forEach((key, button) ->
                ((NavigationButton) button).setCompact(compact, navigationLabels.get(key)));
        content.setMaximumSize(new Dimension(
                breakpoint == ResponsiveController.Breakpoint.ULTRA_WIDE ? 1600 : Integer.MAX_VALUE,
                Integer.MAX_VALUE));
        reportistica.setResponsiveBreakpoint(breakpoint);
        iva.setResponsiveBreakpoint(breakpoint);
        sidebar.revalidate();
        sidebar.repaint();
        navigationItems.revalidate();
        navigationScroll.revalidate();
        contentViewport.revalidate();
    }

    private JPanel createWorkspace() {
        JPanel workspace = new JPanel(new BorderLayout(0, 0));
        workspace.setBackground(Ui.CANVAS);

        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(Ui.CANVAS);
        top.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Ui.SEPARATOR),
                new EmptyBorder(16, 24, 14, 22)));
        pageTitle.setFont(pageTitle.getFont().deriveFont(Font.BOLD, 22f));
        pageTitle.setForeground(Ui.TEXT);
        pageSubtitle.setForeground(Ui.MUTED);
        pageSubtitle.setFont(pageSubtitle.getFont().deriveFont(13f));
        JPanel pageHeading = new JPanel();
        pageHeading.setOpaque(false);
        pageHeading.setLayout(new BoxLayout(pageHeading, BoxLayout.Y_AXIS));
        pageHeading.add(pageTitle);
        pageHeading.add(Box.createVerticalStrut(3));
        pageHeading.add(pageSubtitle);

        JPanel heading = new JPanel(new FlowLayout(FlowLayout.LEFT, 17, 0));
        heading.setOpaque(false);
        heading.add(pageHeading);
        top.add(heading, BorderLayout.WEST);

        JPanel license = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 5));
        license.setOpaque(true);
        license.setBackground(new Color(232, 245, 236));
        license.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(199, 230, 208)),
                BorderFactory.createEmptyBorder(2, 8, 2, 9)));
        JLabel dot = new JLabel("●");
        dot.setForeground(AppConfig.isActivated() ? Ui.SUCCESS : Ui.WARNING);
        licenseText.setText(licenzaLabel());
        licenseText.setFont(licenseText.getFont().deriveFont(12f));
        licenseText.setForeground(Ui.TEXT);
        license.add(dot);
        license.add(licenseText);
        JButton guida = new JButton("Come si usa");
        Ui.styleSecondary(guida);
        guida.setToolTipText("Spiega le voci del programma e come usarle");
        guida.addActionListener(e -> new GuidaDialog(this).setVisible(true));
        JPanel east = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        east.setOpaque(false);
        east.add(guida);
        east.add(license);
        top.add(east, BorderLayout.EAST);

        workspace.add(top, BorderLayout.NORTH);
        contentViewport.setOpaque(false);
        contentViewport.add(content, new GridBagConstraints(
                0, 0, 1, 1, 1, 1, GridBagConstraints.CENTER,
                GridBagConstraints.BOTH, new Insets(0, 0, 0, 0), 0, 0));
        workspace.add(contentViewport, BorderLayout.CENTER);
        return workspace;
    }

    private JPanel createStatusBar() {
        JPanel status = new JPanel(new BorderLayout());
        status.setBackground(Ui.CANVAS);
        status.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Ui.SEPARATOR),
                new EmptyBorder(6, 16, 6, 16)));
        dbConnectionText.setIcon(Ui.icon(Ui.IconName.DATABASE, Ui.MUTED, 14));
        dbConnectionText.setForeground(Ui.MUTED);
        dbConnectionText.setFont(dbConnectionText.getFont().deriveFont(11f));
        activeServerStatus.setForeground(Ui.SUCCESS);
        activeServerStatus.setFont(activeServerStatus.getFont().deriveFont(Font.PLAIN, 11f));
        status.add(dbConnectionText, BorderLayout.WEST);
        status.add(activeServerStatus, BorderLayout.EAST);
        updateServerLabels();
        return status;
    }

    private void selectPage(String key, String title) {
        currentPageKey = key;
        cards.show(content, key);
        pageTitle.setText(title);
        pageSubtitle.setText(switch (key) {
            case "Dashboard" -> "Riepilogo operativo dell'azienda.";
            case "Reportistica" -> "Andamento mensile e classifica clienti per fatturato e tempi d'incasso.";
            case "Clienti" -> "Anagrafiche, recapiti e dati fiscali dei clienti.";
            case "Fornitori" -> "Anagrafiche e documenti dei fornitori.";
            case "Acquisti" -> "Fatture fornitori, scadenze e stato dei pagamenti.";
            case "Server" -> "Gestisci i profili e attiva un database senza riavviare l'applicazione.";
            case "ImportaDB" -> "Importa dati da database SQL/NoSQL, dump JSON e file TXT/CSV.";
            case "IVA" -> "Aliquote, nature IVA e versamenti manuali per periodo.";
            case "Prodotti" -> "Catalogo prodotti e servizi con prezzi aggiornati.";
            case "Fatture" -> "Emissioni, incassi, documenti e scadenze.";
            case "DDT" -> "Documenti di trasporto in acquisto e vendita.";
            case "PreventiviOrdini" -> "Preventivi di vendita e ordini di acquisto.";
            case "Impostazioni" -> "Dati aziendali, preferenze e configurazione email.";
            default -> "";
        });
        navigation.forEach((name, button) -> {
            boolean selected = name.equals(key);
            if (button instanceof NavigationButton navButton) navButton.setActive(selected);
            Ui.IconName iconName = switch (name) {
                case "Dashboard" -> Ui.IconName.DASHBOARD;
                case "Reportistica" -> Ui.IconName.REPORT;
                case "Clienti" -> Ui.IconName.CLIENTS;
                case "Fornitori" -> Ui.IconName.SUPPLIERS;
                case "Acquisti" -> Ui.IconName.PURCHASES;
                case "IVA" -> Ui.IconName.VAT;
                case "Prodotti" -> Ui.IconName.PRODUCTS;
                case "Fatture" -> Ui.IconName.INVOICES;
                case "DDT" -> Ui.IconName.TRANSPORT;
                case "PreventiviOrdini" -> Ui.IconName.QUOTES;
                case "Server" -> Ui.IconName.DATABASE;
                case "ImportaDB" -> Ui.IconName.IMPORT;
                default -> Ui.IconName.SETTINGS;
            };
            button.setIcon(Ui.icon(iconName,
                    selected ? Color.WHITE : new Color(60, 60, 67), 16));
        });
        SwingUtilities.invokeLater(() -> {
            if (key.equals(currentPageKey)) refreshCurrentPage();
        });
    }

    private void scrollSidebarOrPage(java.awt.event.MouseWheelEvent event) {
        JScrollBar sidebarBar = navigationScroll.getVerticalScrollBar();
        boolean sidebarOverflows = navigationItems.getPreferredSize().height
                > navigationScroll.getViewport().getHeight();
        if (sidebarOverflows) {
            int next = sidebarBar.getValue() + event.getUnitsToScroll() * sidebarBar.getUnitIncrement();
            sidebarBar.setValue(Math.max(sidebarBar.getMinimum(),
                    Math.min(next, sidebarBar.getMaximum() - sidebarBar.getVisibleAmount())));
            event.consume();
            return;
        }
        JScrollPane pageScroll = visibleScrollPane(content);
        if (pageScroll == null) return;
        JScrollBar pageBar = pageScroll.getVerticalScrollBar();
        int next = pageBar.getValue() + event.getUnitsToScroll() * pageBar.getUnitIncrement();
        pageBar.setValue(Math.max(pageBar.getMinimum(),
                Math.min(next, pageBar.getMaximum() - pageBar.getVisibleAmount())));
        event.consume();
    }

    private static JScrollPane visibleScrollPane(Component component) {
        if (component instanceof JScrollPane pane && pane.isShowing()) return pane;
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                JScrollPane found = visibleScrollPane(child);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void afterServerSwitch() {
        updateServerLabels();
        refreshCurrentPage();
    }

    private void afterImport() {
        dashboard.refresh();
    }

    private void refreshCurrentPage() {
        switch (currentPageKey) {
            case "Dashboard" -> dashboard.refresh();
            case "Reportistica" -> reportistica.refresh();
            case "Clienti" -> clienti.refresh();
            case "Fornitori" -> fornitori.refresh();
            case "Acquisti" -> acquisti.refresh();
            case "IVA" -> iva.refresh();
            case "Prodotti" -> prodotti.refresh();
            case "Fatture" -> fatture.refresh();
            case "DDT" -> documentiTrasporto.refresh();
            case "PreventiviOrdini" -> preventiviOrdini.refresh();
            case "Server" -> serverPanel.refresh();
            default -> { }
        }
    }

    private void updateServerLabels() {
        AppConfig.ServerProfile profile = AppConfig.activeServerProfile();
        String location = profile.host() + ":" + profile.port() + "/" + profile.database();
        dbBadgeText.setText("<html><b>" + escapeHtml(profile.name())
                + "</b><br><span style='font-size:10px'>" + escapeHtml(profile.database())
                + "</span></html>");
        dbBadgeText.setToolTipText("Server corrente: " + location);
        if (dbBadge != null) dbBadge.setToolTipText("Server corrente: " + location);
        dbConnectionText.setText("  " + location + " — " + profile.name());
        dbConnectionText.setToolTipText("Database attivo: " + location);
        activeServerStatus.setText("Database attivo: " + profile.name());
    }

    private static String licenzaLabel() {
        if (!AppConfig.isActivated()) return "Licenza non attiva";
        return AppConfig.licenseKey().startsWith("DEMO-") ? "Modalità dimostrativa" : "Licenza attiva";
    }

    private static final class CircularBrandMark extends JLabel {
        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            if (isOpaque()) {
                g.setColor(getBackground());
                g.fillOval(0, 0, getWidth(), getHeight());
                g.clip(new java.awt.geom.Ellipse2D.Double(0, 0, getWidth(), getHeight()));
            }
            super.paintComponent(g);
            g.dispose();
        }
    }

    private static final class NavigationButton extends JButton {
        private static final Color NORMAL = Ui.SIDEBAR;
        private static final Color HOVER = Ui.SIDEBAR_HOVER;
        private static final Color ACTIVE = Ui.ACCENT;
        private boolean active;

        private NavigationButton(String label, Icon icon) {
            super(label, icon);
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(8);
            setFont(getFont().deriveFont(Font.PLAIN, 13f));
            setForeground(Ui.TEXT);
            setBackground(NORMAL);
            setFocusPainted(false);
            setBorderPainted(false);
            setOpaque(false);
            setContentAreaFilled(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
            setAlignmentX(Component.LEFT_ALIGNMENT);
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseEntered(java.awt.event.MouseEvent event) {
                    if (!active) {
                        setBackground(HOVER);
                        repaint();
                    }
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent event) {
                    if (!active) {
                        setBackground(NORMAL);
                        repaint();
                    }
                }
            });
        }

        private void setActive(boolean active) {
            this.active = active;
            setForeground(active ? Color.WHITE : Ui.TEXT);
            setBackground(active ? ACTIVE : NORMAL);
            getAccessibleContext().setAccessibleDescription(active ? "Sezione selezionata" : "");
            repaint();
        }

        private void setCompact(boolean compact, String label) {
            setText(compact ? "" : label);
            setToolTipText(compact ? label : null);
            setHorizontalAlignment(compact ? SwingConstants.CENTER : SwingConstants.LEFT);
            setIconTextGap(compact ? 0 : 8);
            setBorder(compact
                    ? BorderFactory.createEmptyBorder(6, 4, 6, 4)
                    : BorderFactory.createEmptyBorder(6, 10, 6, 10));
            getAccessibleContext().setAccessibleName(label);
            revalidate();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (!NORMAL.equals(getBackground())) {
                g.setColor(getBackground());
                g.fillRoundRect(4, 1, getWidth() - 8, getHeight() - 2, 6, 6);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }
}
