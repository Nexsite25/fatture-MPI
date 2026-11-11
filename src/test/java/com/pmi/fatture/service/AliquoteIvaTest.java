package com.pmi.fatture.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AliquoteIvaTest {
    @Test
    void parsesRatesUsingItalianDecimalComma() {
        assertEquals(java.util.List.of(new BigDecimal("22"), new BigDecimal("10.5"), new BigDecimal("4")),
                AliquoteIva.parse("22;10,5;4"));
    }

    @Test
    void rejectsDuplicateAndOutOfRangeRates() {
        assertThrows(IllegalArgumentException.class, () -> AliquoteIva.parse("22;22.00"));
        assertThrows(IllegalArgumentException.class, () -> AliquoteIva.parse("101"));
    }
}
