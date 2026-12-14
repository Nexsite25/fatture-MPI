package com.pmi.fatture.api;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiPageTest {

    @Test
    void disabledWhenPageMissing() {
        ApiPage.Request request = ApiPage.Request.from(Map.of());
        assertFalse(request.enabled());
        assertEquals(0, request.offset());
    }

    @Test
    void parsesPageAndSize() {
        ApiPage.Request request = ApiPage.Request.from(Map.of("page", "3", "size", "25"));
        assertTrue(request.enabled());
        assertEquals(3, request.page());
        assertEquals(25, request.size());
        assertEquals(50, request.offset());
    }

    @Test
    void capsSizeAndRejectsInvalidPage() {
        ApiPage.Request request = ApiPage.Request.from(Map.of("page", "1", "size", "999"));
        assertEquals(ApiPage.MAX_SIZE, request.size());
        assertThrows(IllegalArgumentException.class, () -> ApiPage.Request.from(Map.of("page", "0")));
    }

    @Test
    void envelopeContainsMeta() {
        Map<String, Object> body = ApiPage.envelope(List.of("a", "b"),
                ApiPage.Request.from(Map.of("page", "1", "size", "10")), 42);
        assertEquals(List.of("a", "b"), body.get("items"));
        assertEquals(1, body.get("page"));
        assertEquals(10, body.get("size"));
        assertEquals(42, body.get("total"));
    }
}
