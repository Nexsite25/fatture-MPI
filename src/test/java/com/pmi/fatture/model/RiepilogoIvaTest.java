package com.pmi.fatture.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RiepilogoIvaTest {
    @Test
    void informationalDifferenceSubtractsPurchasesAndPayments() {
        RiepilogoIva row = new RiepilogoIva(1, "gennaio", new BigDecimal("120.00"),
                new BigDecimal("40.00"), new BigDecimal("50.00"));

        assertEquals(new BigDecimal("30.00"), row.differenzaInformativa());
    }
}
