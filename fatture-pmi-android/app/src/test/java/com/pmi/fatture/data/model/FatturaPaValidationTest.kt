package com.pmi.fatture.data.model

import java.math.BigDecimal
import org.junit.Assert.assertTrue
import org.junit.Test

class FatturaPaValidationTest {

    private val azienda = AziendaSettings(
        ragioneSociale = "Demo Srl",
        piva = "12345678901",
        indirizzo = "Via Roma 1",
        cap = "00100",
        citta = "Roma",
        provincia = "RM"
    )

    private val cliente = Cliente(
        id = 1,
        ragioneSociale = "Cliente Spa",
        piva = "10987654321",
        indirizzo = "Via Milano 2",
        cap = "20100",
        citta = "Milano",
        provincia = "MI",
        codiceDestinatario = "ABC1234"
    )

    @Test
    fun zeroVatWithoutNatureIsError() {
        val fattura = Fattura(
            clienteId = cliente.id,
            clienteDenominazione = cliente.ragioneSociale,
            data = "2026-01-15",
            anno = 2026,
            numero = 1,
            righe = listOf(
                RigaFattura(
                    descrizione = "Servizio",
                    quantita = BigDecimal.ONE,
                    prezzoUnitario = BigDecimal("100"),
                    aliquotaIva = BigDecimal.ZERO,
                    naturaIva = ""
                )
            )
        )
        val errors = FatturaPaValidation.validate(fattura, cliente, azienda)
        assertTrue(errors.any { it.contains("natura IVA", ignoreCase = true) })
    }

    @Test
    fun zeroVatWithNatureIsOk() {
        val fattura = Fattura(
            clienteId = cliente.id,
            clienteDenominazione = cliente.ragioneSociale,
            data = "2026-01-15",
            anno = 2026,
            numero = 1,
            righe = listOf(
                RigaFattura(
                    descrizione = "Servizio esente",
                    quantita = BigDecimal.ONE,
                    prezzoUnitario = BigDecimal("100"),
                    aliquotaIva = BigDecimal.ZERO,
                    naturaIva = "N4"
                )
            )
        )
        val errors = FatturaPaValidation.validate(fattura, cliente, azienda)
        assertTrue(errors.none { it.contains("natura IVA", ignoreCase = true) })
    }
}
