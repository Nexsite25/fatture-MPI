package com.pmi.fatture.ui;

import com.pmi.fatture.db.ClienteDao;
import com.pmi.fatture.db.FatturaDao;
import com.pmi.fatture.model.Fattura;
import com.pmi.fatture.service.concurrent.AppExecutors;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Month;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicLong;

public class DashboardPanel extends JPanel {

    enum CustomerCategory {
        BEST_REVENUE("Migliore fatturato", new Color(0x007AFF)),
        WORST_REVENUE("Peggiore fatturato", new Color(0x64D2FF)),
        BEST_PAYER("Migliore pagatore", new Color(0x34C759)),
        WORST_PAYER("Peggiore pagatore", new Color(0xFF3B30));

        private final String label;
        private final Color color;

        CustomerCategory(String label, Color color) {
            this.label = label;
            this.color = color;
        }
    }

    enum PaymentMetric {
        DAYS_OVERDUE("Ritardo rispetto alla scadenza"),
        DAYS_TO_PAYMENT("Giorni tra emissione e incasso");

        private final String label;

        PaymentMetric(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    record CustomerHighlight(FatturaDao.CustomerStats customer, List<CustomerCategory> categories) {
    }

    private record DashboardData(FatturaDao.Stats stats,
                                 List<FatturaDao.MonthlyStats> monthlyStats,
                                 int customerCount,
                                 List<FatturaDao.CustomerStats> customerStats) {
    }

    static Color customerBarColor(List<CustomerCategory> categories) {
        CustomerCategory paymentCategory = firstPresent(categories,
                CustomerCategory.BEST_PAYER, CustomerCategory.WORST_PAYER);
        if (paymentCategory != null) return paymentCategory.color;
        return categories.isEmpty() ? new Color(0xCBD5E1) : categories.getFirst().color;
    }

    static int customerChartPreferredWidth(int customerCount, int viewportWidth) {
        int chartAxesAndMargins = 76 + 78 + 24;
        return Math.max(Math.max(0, viewportWidth),
                chartAxesAndMargins + Math.max(0, customerCount) * 60);
    }

    static int customerChartColumnWidth(int customerCount, int viewportWidth) {
        if (customerCount <= 0) return 120;
        return Math.max(60, Math.min(120,
                (viewportWidth - 76 - 78 - 24) / customerCount));
    }

    private static CustomerCategory firstPresent(List<CustomerCategory> categories,
                                                 CustomerCategory first, CustomerCategory second) {
        if (categories.contains(first)) return first;
        if (categories.contains(second)) return second;
        return null;
    }

    static List<CustomerHighlight> customerHighlights(List<FatturaDao.CustomerStats> customers,
                                                       PaymentMetric paymentMetric) {
        LinkedHashMap<Long, EnumSet<CustomerCategory>> categoriesByCustomer = new LinkedHashMap<>();
        Comparator<FatturaDao.CustomerStats> nameOrder = Comparator
                .comparing(FatturaDao.CustomerStats::cliente, String.CASE_INSENSITIVE_ORDER)
                .thenComparingLong(FatturaDao.CustomerStats::clienteId);
        addExtreme(customers.stream().min(Comparator
                .comparing(FatturaDao.CustomerStats::fatturato, Comparator.reverseOrder())
                .thenComparing(nameOrder)).orElse(null),
                CustomerCategory.BEST_REVENUE, categoriesByCustomer);
        addExtreme(customers.stream().min(Comparator
                .comparing(FatturaDao.CustomerStats::fatturato)
                .thenComparing(nameOrder)).orElse(null),
                CustomerCategory.WORST_REVENUE, categoriesByCustomer);

        Comparator<FatturaDao.CustomerStats> paymentDaysOrder = Comparator
                .comparing((FatturaDao.CustomerStats customer) -> paymentDays(customer, paymentMetric))
                .thenComparing(nameOrder);
        List<FatturaDao.CustomerStats> measured = customers.stream()
                .filter(customer -> paymentDays(customer, paymentMetric) != null).toList();
        addExtreme(measured.stream().min(paymentDaysOrder).orElse(null),
                CustomerCategory.BEST_PAYER, categoriesByCustomer);
        addExtreme(measured.stream().min(Comparator
                        .comparing((FatturaDao.CustomerStats customer) -> paymentDays(customer, paymentMetric),
                                Comparator.reverseOrder())
                        .thenComparing(nameOrder)).orElse(null),
                CustomerCategory.WORST_PAYER, categoriesByCustomer);

        return categoriesByCustomer.entrySet().stream()
                .map(entry -> new CustomerHighlight(
                        customers.stream().filter(customer -> customer.clienteId() == entry.getKey())
                                .findFirst().orElseThrow(),
                        List.copyOf(entry.getValue())))
                .toList();
    }

    static List<CustomerHighlight> customerChartData(List<FatturaDao.CustomerStats> customers,
                                                      PaymentMetric paymentMetric) {
        Map<Long, List<CustomerCategory>> categoriesByCustomer = new HashMap<>();
        for (CustomerHighlight highlight : customerHighlights(customers, paymentMetric)) {
            categoriesByCustomer.put(highlight.customer().clienteId(), highlight.categories());
        }
        return customers.stream()
                .map(customer -> new CustomerHighlight(
                        customer, categoriesByCustomer.getOrDefault(customer.clienteId(), List.of())))
                .toList();
    }

    private static void addExtreme(FatturaDao.CustomerStats customer, CustomerCategory category,
                                   LinkedHashMap<Long, EnumSet<CustomerCategory>> categoriesByCustomer) {
        if (customer != null) {
            categoriesByCustomer.computeIfAbsent(customer.clienteId(),
                    ignored -> EnumSet.noneOf(CustomerCategory.class)).add(category);
        }
    }

    private static BigDecimal paymentDays(FatturaDao.CustomerStats customer, PaymentMetric metric) {
        return metric == PaymentMetric.DAYS_OVERDUE
                ? customer.giorniMediRitardo() : customer.giorniMediPagamento();
    }

    private static final java.time.format.DateTimeFormatter DATE = java.time.format.DateTimeFormatter
            .ofPattern("dd/MM/yyyy");
    private static final Color BILLED_COLOR = Ui.ACCENT;
    private static final Color PAID_COLOR = new Color(52, 199, 89);
    private static final Color KPI_BLUE_BG = new Color(232, 242, 255);
    private static final Color KPI_GREEN_BG = new Color(232, 248, 238);
    private static final Color KPI_PURPLE_BG = new Color(245, 236, 252);
    private static final Color KPI_AMBER_BG = new Color(255, 244, 229);
    private static final Color KPI_GREEN = new Color(36, 138, 61);
    private static final Color KPI_PURPLE = new Color(175, 82, 222);
    private static final Color KPI_AMBER = new Color(196, 112, 0);
    private final JComboBox<Integer> yearSelector = new JComboBox<>();
    private final JComboBox<String> customerMonthSelector = new JComboBox<>();
    private final JComboBox<PaymentMetric> customerPaymentMetricSelector = new JComboBox<>(PaymentMetric.values());
    private final JLabel customerMetricCaption = new JLabel();
    private final JTabbedPane analyticsTabs = new JTabbedPane();
    private final JTabbedPane wideTabs = new JTabbedPane();
    private final IvaDashboardPanel ivaDashboard = new IvaDashboardPanel();
    private JPanel annualAnalytics;
    private JPanel customerAnalytics;
    private JSplitPane wideAnalytics;
    private ResponsiveController.Breakpoint responsiveBreakpoint = ResponsiveController.Breakpoint.STANDARD;
    private final JLabel billedValue = metricValue();
    private final JLabel paidValue = metricValue();
    private final JLabel collectionRateValue = metricValue();
    private final JLabel invoiceCountValue = metricValue();
    private final JLabel outstandingValue = new JLabel("—");
    private final JLabel openInvoicesValue = new JLabel("—");
    private final JLabel averageInvoiceValue = new JLabel("—");
    private final JLabel customersValue = new JLabel("—");
    private final JLabel collectionCaption = new JLabel(" ");
    private final CollectionBar collectionBar = new CollectionBar();
    private final MonthlyChart chart = new MonthlyChart();
    private final CustomerChart customerChart = new CustomerChart();
    private final DefaultTableModel customerModel = new DefaultTableModel(new String[]{
            "Cliente", "Fatture", "Fatturato", "Incassato", "Assolvimento",
            "Ritardo medio (gg)", "Emissione-incasso (gg)"
    }, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable customerTable = new JTable(customerModel);
    private List<FatturaDao.CustomerStats> customerStats = List.of();
    private List<FatturaDao.CustomerStats> visibleCustomerStats = List.of();
    private final AtomicLong refreshGeneration = new AtomicLong();
    private boolean loadingYears;

    public DashboardPanel() {
        setLayout(new BorderLayout(0, 18));
        setBorder(new EmptyBorder(20, 25, 22, 25));
        setBackground(Ui.CANVAS);

        add(createHeader(), BorderLayout.NORTH);
        annualAnalytics = createAnalytics();
        customerAnalytics = createCustomerAnalytics();
        analyticsTabs.addTab("Andamento annuale", annualAnalytics);
        analyticsTabs.addTab("Analisi clienti", customerAnalytics);
        add(analyticsTabs, BorderLayout.CENTER);
        Ui.styleTable(customerTable);
        customerTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent event) {
                if (event.getClickCount() == 2) showCustomerInvoices();
            }
        });

        yearSelector.addActionListener(e -> {
            if (!loadingYears) refresh();
        });
        customerMonthSelector.addActionListener(e -> refresh());
        customerPaymentMetricSelector.addActionListener(e -> updateCustomerChart());
        loadYears();
    }

    void setResponsiveBreakpoint(ResponsiveController.Breakpoint breakpoint) {
        if (responsiveBreakpoint == breakpoint) return;
        responsiveBreakpoint = breakpoint;
        if (breakpoint == ResponsiveController.Breakpoint.ULTRA_WIDE) {
            analyticsTabs.removeAll();
            remove(analyticsTabs);
            wideAnalytics = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                    customerAnalytics, ivaDashboard);
            wideAnalytics.setResizeWeight(0.62);
            wideAnalytics.setDividerLocation(0.62);
            wideAnalytics.setBorder(null);
            wideAnalytics.setOpaque(false);
            wideTabs.addTab("Analisi clienti e IVA", wideAnalytics);
            wideTabs.addTab("Andamento annuale", annualAnalytics);
            add(wideTabs, BorderLayout.CENTER);
        } else if (wideAnalytics != null) {
            wideAnalytics.setLeftComponent(null);
            wideAnalytics.setRightComponent(null);
            wideTabs.removeAll();
            remove(wideTabs);
            analyticsTabs.addTab("Andamento annuale", annualAnalytics);
            analyticsTabs.addTab("Analisi clienti", customerAnalytics);
            add(analyticsTabs, BorderLayout.CENTER);
            wideAnalytics = null;
        }
        if (breakpoint == ResponsiveController.Breakpoint.ULTRA_WIDE) {
            Integer year = (Integer) yearSelector.getSelectedItem();
            ivaDashboard.refresh(year == null ? java.time.Year.now().getValue() : year);
        }
        revalidate();
        repaint();
    }

    public void refresh() {
        Integer year = (Integer) yearSelector.getSelectedItem();
        if (year == null) return;
        if (responsiveBreakpoint == ResponsiveController.Breakpoint.ULTRA_WIDE) {
            ivaDashboard.refresh(year);
        }
        int month = customerMonthSelector.getSelectedIndex();
        long generation = refreshGeneration.incrementAndGet();
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                DashboardData data = new DashboardData(
                        FatturaDao.stats(year),
                        FatturaDao.statsMensili(year),
                        ClienteDao.count(),
                        FatturaDao.statsPerCliente(year, month));
                SwingUtilities.invokeLater(() -> {
                    if (generation == refreshGeneration.get()) apply(data);
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    if (generation == refreshGeneration.get()) {
                        Ui.error(this, "Impossibile aggiornare la reportistica: " + ex.getMessage());
                    }
                });
            }
        });
    }

    private void apply(DashboardData data) {
        FatturaDao.Stats stats = data.stats();
        customerStats = data.customerStats();
        billedValue.setText(Ui.eur(stats.fatturato()));
        paidValue.setText(Ui.eur(stats.incassato()));
        invoiceCountValue.setText(String.valueOf(stats.fattureAnno()));

        BigDecimal percentage = stats.fatturato().signum() <= 0
                ? BigDecimal.ZERO
                : stats.incassato().multiply(BigDecimal.valueOf(100))
                        .divide(stats.fatturato(), 1, RoundingMode.HALF_UP);
        collectionRateValue.setText(percentage.stripTrailingZeros().toPlainString() + "%");
        collectionBar.setRate(percentage.doubleValue());
        collectionCaption.setText(stats.fatturato().signum() <= 0
                ? (stats.fatturato().signum() < 0
                    ? "Note di credito nette nell'anno"
                    : stats.fattureAnno() > 0
                        ? "Fatturato azzerato dalle note di credito"
                        : "Nessuna fattura registrata")
                : Ui.eur(stats.incassato()) + " incassati su " + Ui.eur(stats.fatturato()));

        outstandingValue.setText(Ui.eur(stats.fatturato().subtract(stats.incassato())));
        openInvoicesValue.setText(String.valueOf(stats.fattureAperte()));
        BigDecimal average = stats.fattureAnno() == 0
                ? BigDecimal.ZERO
                : stats.fatturato().divide(BigDecimal.valueOf(stats.fattureAnno()), 2, RoundingMode.HALF_UP);
        averageInvoiceValue.setText(Ui.eur(average));
        customersValue.setText(String.valueOf(data.customerCount()));
        chart.setData(data.monthlyStats());
        updateCustomerChart();
    }

    private static String formatDays(BigDecimal days) {
        return days == null ? "N/D" : days.stripTrailingZeros().toPlainString();
    }

    private void updateCustomerChart() {
        PaymentMetric selectedMetric = customerPaymentMetricSelector.getSelectedItem() == null
                ? PaymentMetric.DAYS_OVERDUE
                : customerPaymentMetricSelector.getItemAt(customerPaymentMetricSelector.getSelectedIndex());
        List<CustomerHighlight> highlights = customerChartData(customerStats, selectedMetric);
        customerChart.setData(highlights, selectedMetric);
        long measuredCustomers = customerStats.stream()
                .filter(customer -> paymentDays(customer, selectedMetric) != null).count();
        String metricDescription = selectedMetric == PaymentMetric.DAYS_OVERDUE
                ? "Ritardo medio rispetto alla scadenza (negativo = pagamento anticipato)."
                : "Giorni medi tra emissione della fattura e incasso.";
        customerMetricCaption.setText(measuredCustomers == 0
                ? "Metrica attiva: " + metricDescription + " Nessun dato di pagamento disponibile nel periodo."
                : "Metrica attiva: " + metricDescription);
        visibleCustomerStats = customerStats;
        customerModel.setRowCount(0);
        for (FatturaDao.CustomerStats customer : customerStats) {
            customerModel.addRow(new Object[]{
                    customer.cliente(), customer.fatture(), Ui.eur(customer.fatturato()),
                    Ui.eur(customer.incassato()),
                    customer.percentualeAssolvimento().stripTrailingZeros().toPlainString() + "%",
                    formatDays(customer.giorniMediRitardo()),
                    formatDays(customer.giorniMediPagamento())
            });
        }
    }

    private JPanel createCustomerAnalytics() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setOpaque(false);
        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BorderLayout(12, 0));
        JPanel labels = new JPanel();
        labels.setOpaque(false);
        labels.setLayout(new BoxLayout(labels, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Confronto clienti estremi");
        title.setForeground(Ui.TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 14f));
        JLabel note = new JLabel("Top/flop del periodo; il ritardo considera fatture saldate con scadenza registrata.");
        note.setForeground(Ui.MUTED);
        note.setFont(note.getFont().deriveFont(11f));
        labels.add(title);
        labels.add(Box.createVerticalStrut(4));
        labels.add(note);
        JPanel period = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        period.setOpaque(false);
        period.add(new JLabel("Mese"));
        customerMonthSelector.setPreferredSize(new Dimension(145, 30));
        for (int month = 0; month <= 12; month++) {
            customerMonthSelector.addItem(month == 0 ? "Tutto l'anno"
                    : Month.of(month).getDisplayName(TextStyle.FULL, Locale.ITALIAN));
        }
        period.add(customerMonthSelector);
        customerPaymentMetricSelector.setPreferredSize(new Dimension(225, 30));
        period.add(customerPaymentMetricSelector);
        customerMetricCaption.setForeground(Ui.MUTED);
        customerMetricCaption.setFont(customerMetricCaption.getFont().deriveFont(10f));
        JPanel filters = new JPanel(new BorderLayout(0, 4));
        filters.setOpaque(false);
        filters.add(period, BorderLayout.NORTH);
        filters.add(customerMetricCaption, BorderLayout.SOUTH);
        heading.add(labels, BorderLayout.WEST);
        heading.add(filters, BorderLayout.EAST);
        panel.add(heading, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(customerTable);
        Ui.styleScroll(scroll);
        ResponsiveTableSupport.configure(customerTable, scroll,
                new int[]{220, 80, 130, 130, 110, 125, 150},
                new int[]{135, 60, 90, 90, 90, 100, 120});
        JScrollPane chartScroll = new JScrollPane(customerChart,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        chartScroll.setBorder(BorderFactory.createLineBorder(Ui.BORDER));
        chartScroll.getViewport().setBackground(Color.WHITE);
        chartScroll.setMinimumSize(new Dimension(0, 300));
        chartScroll.getHorizontalScrollBar().setUnitIncrement(80);
        chartScroll.getVerticalScrollBar().setUnitIncrement(40);
        chartScroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent event) {
                int windowHeight = Math.max(0, getHeight());
                customerChart.setViewportSize(
                        chartScroll.getViewport().getWidth(), chartScroll.getViewport().getHeight(),
                        windowHeight);
            }
        });
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, chartScroll, scroll);
        split.setResizeWeight(0.68);
        split.setBorder(null);
        split.setOpaque(false);
        split.setDividerLocation(0.68);
        panel.add(split, BorderLayout.CENTER);
        return panel;
    }

    private void showCustomerInvoices() {
        int row = customerTable.getSelectedRow();
        Integer year = (Integer) yearSelector.getSelectedItem();
        if (row < 0 || year == null) return;
        if (row >= visibleCustomerStats.size()) return;
        long customerId = visibleCustomerStats.get(row).clienteId();
        int month = customerMonthSelector.getSelectedIndex();
        LocalDate from = month == 0 ? LocalDate.of(year, 1, 1) : LocalDate.of(year, month, 1);
        LocalDate to = month == 0 ? LocalDate.of(year, 12, 31) : from.withDayOfMonth(from.lengthOfMonth());
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                List<Fattura> invoices = FatturaDao.findAll(
                               from, to, null, null, null, FatturaDao.SortOrder.ISSUED_NEWEST)
                       .stream().filter(invoice -> invoice.getClienteId() == customerId).toList();
                SwingUtilities.invokeLater(() -> showCustomerInvoices(invoices));
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() ->
                       Ui.error(this, "Impossibile caricare le fatture del cliente: " + ex.getMessage()));
            }
        });
    }

    private void showCustomerInvoices(List<Fattura> invoices) {
        DefaultTableModel model = new DefaultTableModel(
                new String[]{"Numero", "Data", "Stato", "Totale"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (Fattura invoice : invoices) {
            model.addRow(new Object[]{invoice.numeroFormattato(), invoice.getData().format(DATE),
                    invoice.getStato(), Ui.eur(invoice.totale())});
        }
        JTable details = new JTable(model);
        Ui.styleTable(details);
        JScrollPane scroll = new JScrollPane(details);
        Ui.styleScroll(scroll);
        ResponsiveTableSupport.configure(details, scroll,
                new int[]{180, 110, 100, 130}, new int[]{120, 75, 75, 95});
        scroll.setPreferredSize(new Dimension(520, 280));
        JOptionPane.showMessageDialog(this, scroll, "Fatture del cliente", JOptionPane.PLAIN_MESSAGE);
    }

    private static final class CustomerChart extends JPanel {
        private static final Color PAYMENT_COLOR = new Color(175, 82, 222);
        private List<CustomerHighlight> data = List.of();
        private PaymentMetric paymentMetric = PaymentMetric.DAYS_OVERDUE;
        private int viewportWidth = 780;
        private int viewportHeight = 380;
        private int windowHeight;

        private CustomerChart() {
            setOpaque(true);
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(780, 340));
            setMinimumSize(new Dimension(420, 260));
            setBorder(new EmptyBorder(8, 12, 8, 12));
        }

        private void setData(List<CustomerHighlight> data, PaymentMetric paymentMetric) {
            this.data = data;
            this.paymentMetric = paymentMetric;
            updatePreferredSize();
            repaint();
        }

        private void setViewportSize(int width, int height, int parentHeight) {
            boolean changed = false;
            if (width > 0 && width != viewportWidth) {
                viewportWidth = width;
                changed = true;
            }
            if (height > 0 && height != viewportHeight) {
                viewportHeight = height;
                changed = true;
            }
            if (parentHeight > 0 && parentHeight != windowHeight) {
                windowHeight = parentHeight;
                changed = true;
            }
            if (changed) updatePreferredSize();
        }

        private void updatePreferredSize() {
            int preferredWidth = customerChartPreferredWidth(data.size(), viewportWidth);
            FontMetrics metrics = getFontMetrics(getFont().deriveFont(10f));
            int slotWidth = customerChartColumnWidth(data.size(), viewportWidth);
            int maxLabelRows = data.stream().mapToInt(item ->
                    wrapText(item.customer().cliente(), metrics, Math.max(24, slotWidth - 12)).size()
                            + item.categories().stream()
                            .mapToInt(category -> wrapText(category.label, metrics, Math.max(24, slotWidth - 24)).size())
                            .sum()).max().orElse(1);
            int proportionalHeight = (int) Math.round(windowHeight * 0.4);
            int preferredHeight = Math.max(Math.max(380, proportionalHeight), 280 + maxLabelRows * 13);
            Dimension preferred = new Dimension(preferredWidth, preferredHeight);
            if (!preferred.equals(getPreferredSize())) {
                setPreferredSize(preferred);
                revalidate();
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();
            int left = 76;
            int right = 78;
            int top = 82;
            int bottom = height - 100;
            int availablePlotWidth = Math.max(1, width - left - right - 24);
            int plotWidth = Math.max(1, Math.min(availablePlotWidth, data.size() * 120));
            int plotLeft = left + Math.max(0, (availablePlotWidth - plotWidth) / 2);
            int plotHeight = Math.max(1, bottom - top);
            Font regular = getFont().deriveFont(10f);
            FontMetrics metrics = g.getFontMetrics(regular);
            g.setFont(regular);
            g.setColor(Ui.MUTED);
            g.drawString("Fatturato (€)", 2, 15);
            String paymentAxisTitle = paymentMetric.label + " (giorni)";
            g.drawString(paymentAxisTitle, Math.max(left, width - right - metrics.stringWidth(paymentAxisTitle)), 15);
            drawCategoryLegend(g);

            g.setColor(BILLED_COLOR);
            g.fillRoundRect(left, 47, 12, 7, 3, 3);
            g.setColor(Ui.MUTED);
            g.drawString("Fatturato", left + 17, 54);
            g.setColor(PAYMENT_COLOR);
            g.setStroke(new BasicStroke(2f));
            g.drawLine(left + 100, 50, left + 114, 50);
            g.fill(new Ellipse2D.Double(left + 105, 46, 7, 7));
            g.setColor(Ui.MUTED);
            g.drawString(paymentMetric.label, left + 120, 54);

            if (data.isEmpty()) {
                String message = "Nessuna fattura nel periodo selezionato";
                g.drawString(message, Math.max(0, (width - metrics.stringWidth(message)) / 2),
                        Math.max(top + 12, height / 2));
                g.dispose();
                return;
            }

            double minRevenue = Math.min(0, data.stream()
                    .mapToDouble(item -> item.customer().fatturato().doubleValue()).min().orElse(0));
            double maxRevenue = Math.max(0, data.stream()
                    .mapToDouble(item -> item.customer().fatturato().doubleValue()).max().orElse(0));
            if (minRevenue == maxRevenue) maxRevenue = minRevenue + 1;
            double minDays = data.stream().map(item -> paymentDays(item.customer(), paymentMetric))
                    .filter(value -> value != null).mapToDouble(BigDecimal::doubleValue).min().orElse(0);
            double maxDays = data.stream().map(item -> paymentDays(item.customer(), paymentMetric))
                    .filter(value -> value != null).mapToDouble(BigDecimal::doubleValue).max().orElse(1);
            if (minDays == maxDays) {
                minDays -= 1;
                maxDays += 1;
            }
            boolean hasPaymentData = data.stream()
                    .anyMatch(item -> paymentDays(item.customer(), paymentMetric) != null);
            if (!hasPaymentData) {
                String message = paymentMetric == PaymentMetric.DAYS_OVERDUE
                        ? "Nessun pagamento registrato con data e scadenza nel periodo"
                        : "Nessuna data di pagamento registrata nel periodo";
                g.setColor(Ui.MUTED);
                g.drawString(message, left + 10, 72);
            }

            for (int tick = 0; tick <= 4; tick++) {
                double fraction = tick / 4.0;
                int y = bottom - (int) Math.round(plotHeight * fraction);
                double revenue = minRevenue + (maxRevenue - minRevenue) * fraction;
                double days = minDays + (maxDays - minDays) * fraction;
                g.setColor(Ui.SEPARATOR);
                g.setStroke(new BasicStroke(1f));
                g.drawLine(plotLeft, y, plotLeft + plotWidth, y);
                g.setColor(Ui.MUTED);
                String revenueLabel = NumberFormat.getCurrencyInstance(Locale.ITALY).format(revenue);
                String daysLabel = String.format(Locale.ITALY, "%.1f", days);
                g.drawString(revenueLabel, Math.max(0, left - metrics.stringWidth(revenueLabel) - 8),
                        y + metrics.getAscent() / 2);
                g.drawString(daysLabel, width - right + 8, y + metrics.getAscent() / 2);
            }

            int baseline = mapY(0, minRevenue, maxRevenue, top, bottom);
            int count = data.size();
            double slotWidth = (double) plotWidth / count;
            int barWidth = Math.max(10, (int) Math.min(64, slotWidth * 0.42));
            int previousX = -1;
            int previousY = -1;
            for (int i = 0; i < count; i++) {
                CustomerHighlight highlight = data.get(i);
                FatturaDao.CustomerStats customer = highlight.customer();
                int centerX = plotLeft + (int) Math.round(slotWidth * (i + 0.5));
                int revenueY = mapY(customer.fatturato().doubleValue(), minRevenue, maxRevenue, top, bottom);
                g.setColor(customerBarColor(highlight.categories()));
                g.fillRoundRect(centerX - barWidth / 2, Math.min(baseline, revenueY), barWidth,
                        Math.max(2, Math.abs(baseline - revenueY)), 5, 5);

                BigDecimal days = paymentDays(customer, paymentMetric);
                if (days == null) {
                    previousX = -1;
                } else {
                    int daysY = mapY(days.doubleValue(), minDays, maxDays, top, bottom);
                    if (previousX >= 0) {
                        g.setColor(PAYMENT_COLOR);
                        g.setStroke(new BasicStroke(2f));
                        g.drawLine(previousX, previousY, centerX, daysY);
                    }
                    g.setColor(PAYMENT_COLOR);
                    g.fill(new Ellipse2D.Double(centerX - 4, daysY - 4, 8, 8));
                    previousX = centerX;
                    previousY = daysY;
                }

                int labelY = bottom + 17;
                for (String line : wrapText(customer.cliente(), metrics, (int) slotWidth - 12)) {
                    g.setColor(Ui.TEXT);
                    g.drawString(line, centerX - metrics.stringWidth(line) / 2, labelY);
                    labelY += metrics.getHeight();
                }
                for (CustomerCategory category : highlight.categories()) {
                    List<String> categoryLines = wrapText(category.label, metrics, (int) slotWidth - 24);
                    for (int lineIndex = 0; lineIndex < categoryLines.size(); lineIndex++) {
                        String line = categoryLines.get(lineIndex);
                        int textWidth = metrics.stringWidth(line);
                        int textX = centerX - textWidth / 2;
                        if (lineIndex == 0) {
                            textX += 5;
                            g.setColor(category.color);
                            g.fillRoundRect(textX - 10, labelY - metrics.getAscent() + 2, 6, 6, 2, 2);
                        }
                        g.setColor(category.color);
                        g.drawString(line, textX, labelY);
                        labelY += metrics.getHeight();
                    }
                }
            }
            g.dispose();
        }

        private static int mapY(double value, double min, double max, int top, int bottom) {
            double fraction = max == min ? 0 : (value - min) / (max - min);
            return bottom - (int) Math.round((bottom - top) * fraction);
        }

        private static List<String> wrapText(String value, FontMetrics metrics, int maxWidth) {
            List<String> lines = new java.util.ArrayList<>();
            StringBuilder line = new StringBuilder();
            for (String word : value.split("\\s+")) {
                if (metrics.stringWidth(word) > maxWidth) {
                    if (!line.isEmpty()) {
                        lines.add(line.toString());
                        line.setLength(0);
                    }
                    StringBuilder part = new StringBuilder();
                    for (char character : word.toCharArray()) {
                        if (metrics.stringWidth(part.toString() + character) > maxWidth && !part.isEmpty()) {
                            lines.add(part.toString());
                            part.setLength(0);
                        }
                        part.append(character);
                    }
                    line.append(part);
                } else if (line.isEmpty()) {
                    line.append(word);
                } else if (metrics.stringWidth(line + " " + word) <= maxWidth) {
                    line.append(' ').append(word);
                } else {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                }
            }
            if (!line.isEmpty()) lines.add(line.toString());
            return lines.isEmpty() ? List.of("") : List.copyOf(lines);
        }

        private static void drawCategoryLegend(Graphics2D g) {
            FontMetrics metrics = g.getFontMetrics();
            int x = 5;
            int y = 34;
            for (CustomerCategory category : CustomerCategory.values()) {
                int marker = 8;
                g.setColor(category.color);
                g.fillRoundRect(x, y - 7, marker, marker, 3, 3);
                g.setColor(Ui.MUTED);
                g.drawString(category.label, x + marker + 5, y);
                x += marker + 10 + metrics.stringWidth(category.label) + 12;
            }
        }

    }

    private JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);

        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = new JLabel("Rendimento aziendale");
        title.setForeground(Ui.TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        JLabel subtitle = new JLabel("Fatture, note di credito e incassi registrati.");
        subtitle.setForeground(Ui.MUTED);
        subtitle.setFont(subtitle.getFont().deriveFont(12f));
        titles.add(title);
        titles.add(Box.createVerticalStrut(4));
        titles.add(subtitle);
        header.add(titles, BorderLayout.WEST);

        JPanel yearField = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        yearField.setOpaque(false);
        JLabel yearLabel = new JLabel("Anno");
        yearLabel.setForeground(Ui.MUTED);
        yearSelector.setPreferredSize(new Dimension(105, 34));
        yearSelector.setFont(yearSelector.getFont().deriveFont(12f));
        yearField.add(yearLabel);
        yearField.add(yearSelector);
        header.add(yearField, BorderLayout.EAST);
        return header;
    }

    private JPanel createAnalytics() {
        JPanel analytics = new JPanel(new BorderLayout(0, 16));
        analytics.setOpaque(false);
        analytics.add(createKpis(), BorderLayout.NORTH);

        JPanel details = new JPanel(new GridBagLayout());
        details.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0;
        c.gridx = 0;
        c.weightx = 1;
        c.weighty = 1;
        c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(0, 0, 0, 14);
        details.add(createChartCard(), c);

        c.gridx = 1;
        c.weightx = 0;
        c.insets = new Insets(0, 0, 0, 0);
        details.add(createPerformanceCard(), c);
        analytics.add(details, BorderLayout.CENTER);
        return analytics;
    }

    private JPanel createKpis() {
        JPanel kpis = new JPanel(new GridLayout(1, 4, 12, 0));
        kpis.setOpaque(false);
        kpis.add(kpiCard("Fatturato netto", billedValue, "Fatture meno note di credito",
                BILLED_COLOR, KPI_BLUE_BG));
        kpis.add(kpiCard("Incassato", paidValue, "Fatture pagate",
                KPI_GREEN, KPI_GREEN_BG));
        kpis.add(kpiCard("Riscossione", collectionRateValue, "Incassato / fatturato netto",
                KPI_PURPLE, KPI_PURPLE_BG));
        kpis.add(kpiCard("Fatture emesse", invoiceCountValue, "Documenti nell'anno",
                KPI_AMBER, KPI_AMBER_BG));
        return kpis;
    }

    private JPanel createChartCard() {
        JPanel card = cardPanel();
        card.setLayout(new BorderLayout(0, 10));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER),
                new EmptyBorder(16, 18, 12, 18)));

        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        JLabel title = new JLabel("Andamento mensile");
        title.setForeground(Ui.TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 14f));
        heading.add(title, BorderLayout.WEST);

        JPanel legend = new JPanel(new FlowLayout(FlowLayout.RIGHT, 13, 0));
        legend.setOpaque(false);
        legend.add(legendItem("Fatturato netto", BILLED_COLOR));
        legend.add(legendItem("Incassato", PAID_COLOR));
        heading.add(legend, BorderLayout.EAST);

        JLabel note = new JLabel("Valori IVA inclusa, al netto delle note di credito; non rappresentano l'utile netto.");
        note.setForeground(Ui.MUTED);
        note.setFont(note.getFont().deriveFont(10f));
        JPanel titleBlock = new JPanel(new BorderLayout(0, 4));
        titleBlock.setOpaque(false);
        titleBlock.add(heading, BorderLayout.NORTH);
        titleBlock.add(note, BorderLayout.SOUTH);

        card.add(titleBlock, BorderLayout.NORTH);
        card.add(chart, BorderLayout.CENTER);
        return card;
    }

    private JPanel createPerformanceCard() {
        JPanel card = cardPanel();
        card.setPreferredSize(new Dimension(248, 0));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Ui.BORDER),
                new EmptyBorder(17, 18, 16, 18)));

        JLabel title = new JLabel("Indicatori");
        title.setForeground(Ui.TEXT);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 14f));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(title);
        card.add(Box.createVerticalStrut(22));

        addIndicator(card, "Da incassare", outstandingValue, "Totale fatture non ancora pagate");
        addIndicator(card, "Fatture aperte", openInvoicesValue, "Documenti in stato emesso");
        addIndicator(card, "Importo medio", averageInvoiceValue, "Valore medio per fattura");
        addIndicator(card, "Clienti registrati", customersValue, "Anagrafiche presenti in archivio");

        JPanel rate = new JPanel(new BorderLayout(0, 8));
        rate.setOpaque(false);
        rate.setAlignmentX(Component.LEFT_ALIGNMENT);
        rate.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        collectionCaption.setForeground(Ui.MUTED);
        collectionCaption.setFont(collectionCaption.getFont().deriveFont(10f));
        rate.add(collectionCaption, BorderLayout.NORTH);
        rate.add(collectionBar, BorderLayout.CENTER);
        card.add(Box.createVerticalGlue());
        card.add(rate);
        return card;
    }

    private static void addIndicator(JPanel parent, String title, JLabel value, String description) {
        JPanel row = new JPanel(new BorderLayout(0, 3));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));

        JLabel label = new JLabel(title);
        label.setForeground(Ui.MUTED);
        label.setFont(label.getFont().deriveFont(11f));
        value.setForeground(Ui.TEXT);
        value.setFont(value.getFont().deriveFont(Font.BOLD, 16f));
        JLabel hint = new JLabel(description);
        hint.setForeground(Ui.MUTED);
        hint.setFont(hint.getFont().deriveFont(10f));
        row.add(label, BorderLayout.NORTH);
        row.add(value, BorderLayout.CENTER);
        row.add(hint, BorderLayout.SOUTH);
        parent.add(row);
        parent.add(Box.createVerticalStrut(15));
    }

    private static JPanel kpiCard(String title, JLabel value, String caption,
                                  Color accent, Color background) {
        JPanel card = new JPanel();
        card.setBackground(background);
        card.setLayout(new BorderLayout(0, 7));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(accent.brighter()),
                new EmptyBorder(14, 15, 13, 15)));

        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        JLabel label = new JLabel(title);
        label.setForeground(Ui.TEXT);
        label.setFont(label.getFont().deriveFont(11f));
        JPanel dot = new JPanel();
        dot.setBackground(accent);
        dot.setPreferredSize(new Dimension(8, 8));
        titleRow.add(label, BorderLayout.WEST);
        titleRow.add(dot, BorderLayout.EAST);

        value.setFont(value.getFont().deriveFont(Font.BOLD, 20f));
        JLabel hint = new JLabel(caption);
        hint.setForeground(Ui.MUTED);
        hint.setFont(hint.getFont().deriveFont(10f));
        card.add(titleRow, BorderLayout.NORTH);
        card.add(value, BorderLayout.CENTER);
        card.add(hint, BorderLayout.SOUTH);
        card.setMinimumSize(new Dimension(140, 105));
        card.setPreferredSize(new Dimension(180, 108));
        return card;
    }

    private static JPanel cardPanel() {
        JPanel panel = new JPanel();
        panel.setBackground(Color.WHITE);
        return panel;
    }

    private static JPanel legendItem(String text, Color color) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        item.setOpaque(false);
        JPanel line = new JPanel();
        line.setBackground(color);
        line.setPreferredSize(new Dimension(12, 3));
        JLabel label = new JLabel(text);
        label.setForeground(Ui.MUTED);
        label.setFont(label.getFont().deriveFont(10f));
        item.add(line);
        item.add(label);
        return item;
    }

    private void loadYears() {
        loadingYears = true;
        AppExecutors.virtualExecutor().submit(() -> {
            try {
                List<Integer> years = FatturaDao.anniDisponibili();
                int currentYear = java.time.Year.now().getValue();
                if (!years.contains(currentYear)) years.add(0, currentYear);
                SwingUtilities.invokeLater(() -> {
                    yearSelector.removeAllItems();
                    years.forEach(yearSelector::addItem);
                    yearSelector.setSelectedItem(currentYear);
                    loadingYears = false;
                    refresh();
                });
            } catch (RuntimeException ex) {
                SwingUtilities.invokeLater(() -> {
                    loadingYears = false;
                    Ui.error(this, "Impossibile caricare gli anni delle fatture: " + ex.getMessage());
                });
            }
        });
    }

    private static JLabel metricValue() {
        JLabel label = new JLabel("—");
        label.setForeground(Ui.TEXT);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 20f));
        return label;
    }

    private static final class CollectionBar extends JComponent {
        private double rate;

        private CollectionBar() {
            setPreferredSize(new Dimension(180, 7));
            setMinimumSize(new Dimension(80, 7));
        }

        private void setRate(double rate) {
            this.rate = Math.max(0, Math.min(100, rate));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int h = 6;
            int y = (getHeight() - h) / 2;
            g.setColor(Ui.BORDER);
            g.fillRoundRect(0, y, getWidth(), h, h, h);
            g.setColor(PAID_COLOR);
            g.fillRoundRect(0, y, (int) (getWidth() * rate / 100), h, h, h);
            g.dispose();
        }
    }

    private static final class MonthlyChart extends JPanel {
        private static final String[] MONTHS = java.util.Arrays.stream(Month.values())
                .map(month -> month.getDisplayName(TextStyle.SHORT, Locale.ITALIAN)
                        .replace(".", ""))
                .toArray(String[]::new);
        private static final NumberFormat AXIS_FORMAT = NumberFormat.getCompactNumberInstance(
                Locale.ITALY, NumberFormat.Style.SHORT);
        private List<FatturaDao.MonthlyStats> data = List.of();

        private MonthlyChart() {
            setOpaque(false);
            setPreferredSize(new Dimension(560, 335));
            setMinimumSize(new Dimension(340, 250));
        }

        private void setData(List<FatturaDao.MonthlyStats> data) {
            this.data = List.copyOf(data);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setFont(getFont().deriveFont(10f));

            int left = 56;
            int right = 12;
            int top = 16;
            int bottom = 32;
            int plotWidth = Math.max(1, getWidth() - left - right);
            int plotHeight = Math.max(1, getHeight() - top - bottom);
            double max = data.stream()
                    .mapToDouble(month -> Math.max(month.fatturato().doubleValue(),
                            month.incassato().doubleValue()))
                    .max().orElse(0);
            double min = data.stream()
                    .mapToDouble(month -> Math.min(month.fatturato().doubleValue(),
                            month.incassato().doubleValue()))
                    .min().orElse(0);
            boolean hasData = max > 0 || min < 0;
            double bound = Math.max(Math.abs(max), Math.abs(min));
            double axisMax = Math.max(1, Math.ceil(bound / 4.0) * 4.0);
            double axisMin = min < 0 ? -axisMax : 0;
            double axisRange = axisMax - axisMin;

            for (int i = 0; i <= 4; i++) {
                int y = top + plotHeight - (plotHeight * i / 4);
                g.setColor(Ui.SEPARATOR);
                g.drawLine(left, y, left + plotWidth, y);
                g.setColor(Ui.MUTED);
                String tick = "€" + formatAxisValue(axisMin + axisRange * i / 4);
                FontMetrics fm = g.getFontMetrics();
                g.drawString(tick, left - fm.stringWidth(tick) - 8, y + 4);
            }

            for (int month = 0; month < 12; month++) {
                int x = xForMonth(month, left, plotWidth);
                g.setColor(Ui.MUTED);
                FontMetrics fm = g.getFontMetrics();
                String label = MONTHS[month];
                g.drawString(label, x - fm.stringWidth(label) / 2,
                        top + plotHeight + 19);
            }

            if (!hasData) {
                String message = "Nessuna fattura registrata per questo anno";
                FontMetrics fm = g.getFontMetrics();
                g.setColor(Ui.MUTED);
                g.drawString(message, left + (plotWidth - fm.stringWidth(message)) / 2,
                        top + plotHeight / 2);
                g.dispose();
                return;
            }

            drawSeries(g, left, top, plotWidth, plotHeight, axisMin, axisMax, true, BILLED_COLOR);
            drawSeries(g, left, top, plotWidth, plotHeight, axisMin, axisMax, false, PAID_COLOR);
            g.dispose();
        }

        private void drawSeries(Graphics2D g, int left, int top, int width, int height,
                                double min, double max, boolean billed, Color color) {
            if (data.isEmpty()) return;
            Path2D line = new Path2D.Double();
            int points = 0;
            for (int i = 0; i < Math.min(12, data.size()); i++) {
                FatturaDao.MonthlyStats month = data.get(i);
                double amount = billed ? month.fatturato().doubleValue() : month.incassato().doubleValue();
                int x = xForMonth(i, left, width);
                int y = top + height - (int) Math.round(height * (amount - min) / (max - min));
                if (points++ == 0) line.moveTo(x, y);
                else line.lineTo(x, y);
            }
            g.setColor(color);
            g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(line);

            for (int i = 0; i < Math.min(12, data.size()); i++) {
                FatturaDao.MonthlyStats month = data.get(i);
                double amount = billed ? month.fatturato().doubleValue() : month.incassato().doubleValue();
                int x = xForMonth(i, left, width);
                int y = top + height - (int) Math.round(height * (amount - min) / (max - min));
                g.setColor(Color.WHITE);
                g.fill(new Ellipse2D.Double(x - 4.5, y - 4.5, 9, 9));
                g.setColor(color);
                g.fill(new Ellipse2D.Double(x - 3, y - 3, 6, 6));
            }
        }

        private static int xForMonth(int monthIndex, int left, int width) {
            return left + (int) Math.round(width * (monthIndex + 0.5) / 12);
        }

        private static String formatAxisValue(double value) {
            if (value >= 1000) return AXIS_FORMAT.format(value);
            NumberFormat format = NumberFormat.getNumberInstance(Locale.ITALY);
            format.setMaximumFractionDigits(0);
            return format.format(value);
        }
    }
}
