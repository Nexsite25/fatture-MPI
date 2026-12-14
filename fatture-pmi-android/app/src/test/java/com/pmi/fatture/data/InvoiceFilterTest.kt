package com.pmi.fatture.data

import com.pmi.fatture.data.model.Fattura
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class InvoiceFilterTest {

    private val sample = listOf(
        Fattura(id = 1, numero = 1, anno = 2026, data = "2026-01-10", clienteDenominazione = "Alpha", totale = BigDecimal("100"), stato = "EMESSA"),
        Fattura(id = 2, numero = 2, anno = 2026, data = "2026-02-10", clienteDenominazione = "Beta Spa", totale = BigDecimal("50"), stato = "PAGATA"),
        Fattura(id = 3, numero = 3, anno = 2026, data = "2026-03-10", clienteDenominazione = "Alpha", totale = BigDecimal("200"), stato = "EMESSA")
    )

    @Test
    fun filtersByStatusAndQuery() {
        val result = InvoiceFilter.filter(
            invoices = sample,
            query = "Alpha",
            dataDa = null,
            dataA = null,
            oraDa = null,
            oraA = null,
            stato = "EMESSA",
            ordine = "importo_desc"
        )
        assertEquals(2, result.size)
        assertEquals(3L, result.first().id)
        assertEquals(1L, result.last().id)
    }

    @Test
    fun filtersByDateRange() {
        val result = InvoiceFilter.filter(
            invoices = sample,
            query = "",
            dataDa = "2026-02-01",
            dataA = "2026-02-28",
            oraDa = null,
            oraA = null,
            stato = null,
            ordine = "emessa_asc"
        )
        assertEquals(1, result.size)
        assertEquals(2L, result.single().id)
    }
}
