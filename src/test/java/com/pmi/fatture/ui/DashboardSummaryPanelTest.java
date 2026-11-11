package com.pmi.fatture.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DashboardSummaryPanelTest {

    @Test
    void choosesKpiColumnsFromAvailableViewportWidth() {
        assertEquals(1, DashboardSummaryPanel.columnsForWidth(999));
        assertEquals(2, DashboardSummaryPanel.columnsForWidth(1000));
        assertEquals(2, DashboardSummaryPanel.columnsForWidth(1300));
        assertEquals(3, DashboardSummaryPanel.columnsForWidth(1301));
        assertEquals(3, DashboardSummaryPanel.columnsForWidth(1600));
    }

    @Test
    void keepsVerticalScrollVisibleOnShortWindows() {
        assertEquals(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS,
                DashboardSummaryPanel.verticalScrollPolicy(649));
        assertEquals(javax.swing.ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                DashboardSummaryPanel.verticalScrollPolicy(650));
    }
}
