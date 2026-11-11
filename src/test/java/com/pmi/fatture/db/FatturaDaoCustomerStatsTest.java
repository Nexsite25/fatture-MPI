package com.pmi.fatture.db;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FatturaDaoCustomerStatsTest {
    @Test
    void calculatesCustomerCollectionPercentageFromNetAmounts() {
        FatturaDao.CustomerStats stats = new FatturaDao.CustomerStats(
                1, "Cliente", 2, new BigDecimal("100.00"), new BigDecimal("75.00"), new BigDecimal("12.5"));

        assertEquals(new BigDecimal("75.0"), stats.percentualeAssolvimento());
    }

    @Test
    void returnsZeroCollectionPercentageWhenNetBilledAmountIsNotPositive() {
        FatturaDao.CustomerStats stats = new FatturaDao.CustomerStats(
                1, "Cliente", 0, BigDecimal.ZERO, BigDecimal.ZERO, null);

        assertEquals(BigDecimal.ZERO, stats.percentualeAssolvimento());
    }

    @Test
    void rejectsInvalidCustomerStatsMonth() {
        assertThrows(IllegalArgumentException.class, () -> FatturaDao.statsPerCliente(2026, 13));
    }
}
