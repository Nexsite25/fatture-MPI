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
}
