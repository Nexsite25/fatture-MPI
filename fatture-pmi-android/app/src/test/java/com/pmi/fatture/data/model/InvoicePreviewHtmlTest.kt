package com.pmi.fatture.data.model

import java.math.BigDecimal
import org.junit.Assert.assertTrue
import org.junit.Test

class InvoicePreviewHtmlTest {

    @Test
    fun previewContainsTotal() {
        val fattura = Fattura(
            numero = 3,
            anno = 2026,
            data = "2026-03-10",
            clienteDenominazione = "Cliente Demo",
            imponibile = BigDecimal("100.00"),
            iva = BigDecimal("22.00"),
            totale = BigDecimal("122.00"),
            righe = listOf(
                RigaFattura(
                    descrizione = "Consulenza",
                    quantita = BigDecimal.ONE,
                    prezzoUnitario = BigDecimal("100"),
                    aliquotaIva = BigDecimal("22")
                )
            )
        )
        val html = InvoicePreviewHtml.of(
            fattura,
            AziendaSettings(ragioneSociale = "Mia Azienda", piva = "12345678901")
        )
        assertTrue(html.contains("TOTALE"))
        assertTrue(html.contains("122,00") || html.contains("122.00"))
        assertTrue(html.contains("Consulenza"))
        assertTrue(html.contains("Mia Azienda"))
    }
}
