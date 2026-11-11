package com.pmi.fatture.data.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiModelTest {
    private val gson = Gson()

    @Test
    fun decodesSupplierInvoiceFieldsReturnedByDesktopApi() {
        val invoice = gson.fromJson(
            """
            {
              "id": 12,
              "fornitore": "Fornitore S.r.l.",
              "numero": "A-12",
              "data": "2026-10-20",
              "dataScadenza": "2026-11-20",
              "pagataIl": null,
              "totale": 122.00
            }
            """.trimIndent(),
            DocumentoFornitore::class.java
        )

        assertEquals(12L, invoice.id)
        assertEquals("Fornitore S.r.l.", invoice.fornitoreNome)
        assertEquals("2026-11-20", invoice.scadenza)
        assertEquals("DA_PAGARE", invoice.stato)
    }

    @Test
    fun derivesPaidSupplierInvoiceStateFromPaymentDate() {
        val invoice = gson.fromJson(
            """{"pagataIl":"2026-10-20"}""",
            DocumentoFornitore::class.java
        )

        assertEquals("PAGATA", invoice.stato)
    }

    @Test
    fun decodesPagedDashboardCustomerInsights() {
        val page = gson.fromJson(
            """
            {
              "items": [{
                "clienteId": 7,
                "cliente": "Cliente S.r.l.",
                "fatture": 3,
                "fatturato": 1200.00,
                "incassato": 900.00,
                "giorniMediPagamento": 12.5,
                "giorniMediRitardo": -2.0,
                "percentualeAssolvimento": 75.0,
                "ruoli": ["BEST_REVENUE", "BEST_PAYER"]
              }],
              "page": 1,
              "limit": 20,
              "total": 1,
              "totalPages": 1,
              "datiPagamentoMancanti": false
            }
            """.trimIndent(),
            CustomerInsightPage::class.java
        )

        assertEquals(1L, page.total)
        assertEquals("Cliente S.r.l.", page.items.single().cliente)
        assertEquals(listOf("BEST_REVENUE", "BEST_PAYER"), page.items.single().ruoli)
        assertEquals(false, page.datiPagamentoMancanti)
    }
}
