package com.pmi.fatture.ui;

import com.pmi.fatture.db.FatturaDao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.awt.Color;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DashboardPanelTest {
    @Test
    void selectsAndCombinesCustomerExtremesForBothPaymentMetrics() {
        FatturaDao.CustomerStats highRevenue = customer(1, "Alfa", "5000", "40", "0");
        FatturaDao.CustomerStats lowRevenue = customer(2, "Beta", "100", "5", "50");
        FatturaDao.CustomerStats middle = customer(3, "Gamma", "2000", "10", "10");
        FatturaDao.CustomerStats noDueDate = customer(4, "Delta", "3500", "20", null);
        List<FatturaDao.CustomerStats> customers = List.of(highRevenue, lowRevenue, middle, noDueDate);

        List<DashboardPanel.CustomerHighlight> overdue =
                DashboardPanel.customerHighlights(customers, DashboardPanel.PaymentMetric.DAYS_OVERDUE);
        List<DashboardPanel.CustomerHighlight> elapsed =
                DashboardPanel.customerHighlights(customers, DashboardPanel.PaymentMetric.DAYS_TO_PAYMENT);

        assertEquals(2, overdue.size());
        assertEquals(List.of(DashboardPanel.CustomerCategory.BEST_REVENUE,
                        DashboardPanel.CustomerCategory.BEST_PAYER),
                find(overdue, 1).categories());
        assertEquals(List.of(DashboardPanel.CustomerCategory.WORST_REVENUE,
                        DashboardPanel.CustomerCategory.WORST_PAYER),
                find(overdue, 2).categories());
        assertEquals(2, elapsed.size());
        assertEquals(List.of(DashboardPanel.CustomerCategory.BEST_REVENUE,
                        DashboardPanel.CustomerCategory.WORST_PAYER),
                find(elapsed, 1).categories());
        assertEquals(List.of(DashboardPanel.CustomerCategory.WORST_REVENUE,
                        DashboardPanel.CustomerCategory.BEST_PAYER),
                find(elapsed, 2).categories());
    }

    @Test
    void returnsRevenueExtremesWithoutPaymentMetrics() {
        List<FatturaDao.CustomerStats> customers = List.of(
                customer(1, "Alfa", "100", null, null),
                customer(2, "Beta", "900", null, null));

        List<DashboardPanel.CustomerHighlight> highlights =
                DashboardPanel.customerHighlights(customers, DashboardPanel.PaymentMetric.DAYS_OVERDUE);

        assertEquals(2, highlights.size());
        assertEquals(List.of(DashboardPanel.CustomerCategory.BEST_REVENUE),
                find(highlights, 2).categories());
        assertEquals(List.of(DashboardPanel.CustomerCategory.WORST_REVENUE),
                find(highlights, 1).categories());
    }

    @Test
    void chartIncludesEveryCustomerAndMarksOnlyMetricExtremes() {
        List<FatturaDao.CustomerStats> customers = List.of(
                customer(1, "Alfa", "900", "40", "20"),
                customer(2, "Beta", "500", "20", "10"),
                customer(3, "Gamma", "100", "5", "0"));

        List<DashboardPanel.CustomerHighlight> chartData =
                DashboardPanel.customerChartData(customers, DashboardPanel.PaymentMetric.DAYS_OVERDUE);

        assertEquals(3, chartData.size());
        assertEquals(List.of(DashboardPanel.CustomerCategory.BEST_REVENUE,
                        DashboardPanel.CustomerCategory.WORST_PAYER),
                find(chartData, 1).categories());
        assertEquals(List.of(), find(chartData, 2).categories());
        assertEquals(List.of(DashboardPanel.CustomerCategory.WORST_REVENUE,
                        DashboardPanel.CustomerCategory.BEST_PAYER),
                find(chartData, 3).categories());
    }

    @Test
    void chartUsesRequestedColorsForHighlightedAndRegularCustomers() {
        assertEquals(new Color(0x007AFF),
                DashboardPanel.customerBarColor(List.of(DashboardPanel.CustomerCategory.BEST_REVENUE)));
        assertEquals(new Color(0x64D2FF),
                DashboardPanel.customerBarColor(List.of(DashboardPanel.CustomerCategory.WORST_REVENUE)));
        assertEquals(new Color(0x34C759),
                DashboardPanel.customerBarColor(List.of(DashboardPanel.CustomerCategory.BEST_PAYER)));
        assertEquals(new Color(0xFF3B30),
                DashboardPanel.customerBarColor(List.of(DashboardPanel.CustomerCategory.WORST_PAYER)));
        assertEquals(new Color(0x34C759), DashboardPanel.customerBarColor(List.of(
                DashboardPanel.CustomerCategory.BEST_REVENUE, DashboardPanel.CustomerCategory.BEST_PAYER)));
        assertEquals(new Color(0xFF3B30), DashboardPanel.customerBarColor(List.of(
                DashboardPanel.CustomerCategory.BEST_REVENUE, DashboardPanel.CustomerCategory.WORST_PAYER)));
        assertEquals(new Color(0xCBD5E1), DashboardPanel.customerBarColor(List.of()));
    }

    @Test
    void chartUsesFlexibleColumnsAndScrollsOnlyBelowMinimumWidth() {
        assertEquals(800, DashboardPanel.customerChartPreferredWidth(0, 800));
        assertEquals(800, DashboardPanel.customerChartPreferredWidth(10, 800));
        assertEquals(838, DashboardPanel.customerChartPreferredWidth(11, 800));
        assertEquals(60, DashboardPanel.customerChartColumnWidth(20, 500));
        assertEquals(120, DashboardPanel.customerChartColumnWidth(2, 1_000));
    }

    private static FatturaDao.CustomerStats customer(long id, String name, String revenue,
                                                       String elapsedDays, String overdueDays) {
        return new FatturaDao.CustomerStats(id, name, 1,
                new BigDecimal(revenue), BigDecimal.ZERO,
                elapsedDays == null ? null : new BigDecimal(elapsedDays),
                overdueDays == null ? null : new BigDecimal(overdueDays));
    }

    private static DashboardPanel.CustomerHighlight find(List<DashboardPanel.CustomerHighlight> highlights,
                                                          long customerId) {
        return highlights.stream()
                .filter(highlight -> highlight.customer().clienteId() == customerId)
                .findFirst().orElseThrow();
    }
}
