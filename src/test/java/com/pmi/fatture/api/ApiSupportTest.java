package com.pmi.fatture.api;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApiSupportTest {

    @Test
    void parsesOptionalInstant() {
        assertNull(ApiSupport.optionalInstant(null));
        assertNull(ApiSupport.optionalInstant(" "));
        Instant instant = ApiSupport.optionalInstant("2026-01-15T10:00:00Z");
        assertEquals(Instant.parse("2026-01-15T10:00:00Z"), instant);
        assertThrows(IllegalArgumentException.class, () -> ApiSupport.optionalInstant("ieri"));
    }

    @Test
    void positiveIdRejectsInvalid() {
        assertEquals(12L, ApiSupport.positiveId("12"));
        assertThrows(IllegalArgumentException.class, () -> ApiSupport.positiveId("0"));
        assertThrows(IllegalArgumentException.class, () -> ApiSupport.positiveId("x"));
    }
}
