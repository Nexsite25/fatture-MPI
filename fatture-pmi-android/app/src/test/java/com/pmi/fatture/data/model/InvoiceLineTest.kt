package com.pmi.fatture.data.model

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class InvoiceLineTest {
    @Test
    fun appliesDiscountBeforeCalculatingVat() {
        val line = RigaFattura(
            quantita = BigDecimal("2"),
            prezzoUnitario = BigDecimal("50"),
            scontoPercentuale = BigDecimal("10"),
            aliquotaIva = BigDecimal("22")
        )

        assertEquals(BigDecimal("90.00"), line.imponibile)
        assertEquals(BigDecimal("19.80"), line.iva)
    }

    @Test
    fun doesNotChargeVatForExemptNature() {
        val line = RigaFattura(
            quantita = BigDecimal.ONE,
            prezzoUnitario = BigDecimal("100"),
            aliquotaIva = BigDecimal("22"),
            naturaIva = "N2.1"
        )

        assertEquals(BigDecimal("100.00"), line.imponibile)
        assertEquals(BigDecimal("0.00"), line.iva)
    }

    @Test
    fun keepsVatWhenNatureCodeIsUnknown() {
        val line = RigaFattura(
            quantita = BigDecimal.ONE,
            prezzoUnitario = BigDecimal("100"),
            aliquotaIva = BigDecimal("22"),
            naturaIva = "esente"
        )

        assertEquals(BigDecimal("22.00"), line.iva)
    }
}
