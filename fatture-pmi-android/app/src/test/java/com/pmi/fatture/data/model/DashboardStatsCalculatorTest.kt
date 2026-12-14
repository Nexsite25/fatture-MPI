package com.pmi.fatture.data.model

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardStatsCalculatorTest {

    @Test
    fun unpaidSupplierTotalIgnoresPaidPurchases() {
        val purchases = listOf(
            DocumentoFornitore(id = 1, data = "2026-03-01", totale = BigDecimal("100.00"), pagataIl = null),
            DocumentoFornitore(id = 2, data = "2026-04-01", totale = BigDecimal("50.00"), pagataIl = "2026-04-10"),
            DocumentoFornitore(id = 3, data = "2026-05-01", totale = BigDecimal("25.50"), pagataIl = null)
        )
        assertEquals(BigDecimal("125.50"), DashboardStatsCalculator.unpaidSupplierTotal(purchases))
    }

    @Test
    fun statsIncludesDaPagareFornitoriForSelectedYearOnly() {
        val invoices = listOf(
            Fattura(id = 1, numero = 1, anno = 2026, data = "2026-01-15", totale = BigDecimal("200.00"), stato = "EMESSA"),
            Fattura(id = 2, numero = 2, anno = 2026, data = "2026-02-15", totale = BigDecimal("80.00"), stato = "PAGATA"),
            Fattura(id = 3, numero = 1, anno = 2025, data = "2025-12-01", totale = BigDecimal("999.00"), stato = "EMESSA")
        )
        val purchases = listOf(
            DocumentoFornitore(id = 1, data = "2026-06-01", totale = BigDecimal("40.00"), pagataIl = null),
            DocumentoFornitore(id = 2, data = "2025-06-01", totale = BigDecimal("500.00"), pagataIl = null),
            DocumentoFornitore(id = 3, data = "2026-07-01", totale = BigDecimal("10.00"), pagataIl = "2026-07-02")
        )

        val stats = DashboardStatsCalculator.fromInvoicesAndPurchases(
            anno = 2026,
            invoices = invoices,
            purchases = purchases,
            clientiCount = 7
        )

        assertEquals(2, stats.fattureAnno)
        assertEquals(BigDecimal("280.00"), stats.fatturato)
        assertEquals(BigDecimal("80.00"), stats.incassato)
        assertEquals(1, stats.fattureAperte)
        assertEquals(BigDecimal("40.00"), stats.daPagareFornitori)
        assertEquals(7, stats.clienti)
    }

    @Test
    fun unpaidSupplierTotalIsZeroWhenAllPaid() {
        val purchases = listOf(
            DocumentoFornitore(id = 1, data = "2026-01-01", totale = BigDecimal("10"), pagataIl = "2026-01-02")
        )
        assertEquals(BigDecimal.ZERO, DashboardStatsCalculator.unpaidSupplierTotal(purchases))
    }
}
