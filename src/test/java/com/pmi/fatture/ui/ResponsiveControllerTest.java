package com.pmi.fatture.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResponsiveControllerTest {

    @Test
    void selectsBreakpointAtWidthBoundaries() {
        assertEquals(ResponsiveController.Breakpoint.COMPACT,
                ResponsiveController.breakpointForWidth(1099));
        assertEquals(ResponsiveController.Breakpoint.STANDARD,
                ResponsiveController.breakpointForWidth(1100));
        assertEquals(ResponsiveController.Breakpoint.STANDARD,
                ResponsiveController.breakpointForWidth(1920));
        assertEquals(ResponsiveController.Breakpoint.ULTRA_WIDE,
                ResponsiveController.breakpointForWidth(1921));
    }

    @Test
    void rejectsNegativeWidth() {
        assertThrows(IllegalArgumentException.class,
                () -> ResponsiveController.breakpointForWidth(-1));
    }
}
