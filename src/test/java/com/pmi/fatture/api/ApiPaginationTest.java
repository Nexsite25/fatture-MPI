package com.pmi.fatture.api;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ApiPaginationTest {

    @Test
    void suppliesPaginationDefaults() {
        assertEquals(1, ApiServer.paginationParameter(Map.of(), "page", 1, Integer.MAX_VALUE));
        assertEquals(20, ApiServer.paginationParameter(Map.of(), "limit", 20, 100));
    }

    @Test
    void acceptsValidPaginationValues() {
        assertEquals(3, ApiServer.paginationParameter(Map.of("page", "3"), "page", 1, Integer.MAX_VALUE));
        assertEquals(50, ApiServer.paginationParameter(Map.of("limit", "50"), "limit", 20, 100));
    }

    @Test
    void rejectsInvalidPaginationValues() {
        assertThrows(IllegalArgumentException.class,
                () -> ApiServer.paginationParameter(Map.of("page", "0"), "page", 1, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class,
                () -> ApiServer.paginationParameter(Map.of("limit", "101"), "limit", 20, 100));
        assertThrows(IllegalArgumentException.class,
                () -> ApiServer.paginationParameter(Map.of("limit", "many"), "limit", 20, 100));
    }

    @Test
    void validatesDashboardFilters() {
        assertEquals(2026, ApiServer.boundedInteger(Map.of("year", "2026"), "year", 2026, 1900, 9999));
        assertEquals(0, ApiServer.boundedInteger(Map.of(), "month", 0, 0, 12));
        assertThrows(IllegalArgumentException.class,
                () -> ApiServer.boundedInteger(Map.of("month", "13"), "month", 0, 0, 12));
    }
}
