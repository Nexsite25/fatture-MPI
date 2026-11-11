package com.pmi.fatture.data.model

import java.math.BigDecimal

object NaturaIva {
    private val codici = setOf(
        "N1", "N2.1", "N2.2",
        "N3.1", "N3.2", "N3.3", "N3.4", "N3.5", "N3.6",
        "N4", "N5",
        "N6.1", "N6.2", "N6.3", "N6.4", "N6.5", "N6.6", "N6.7", "N6.8", "N6.9",
        "N7"
    )

    fun esente(codice: String?): Boolean =
        codice != null && codici.any { it.equals(codice.trim(), ignoreCase = true) }

    fun valida(codice: String?) {
        val value = codice?.trim().orEmpty()
        if (value.isNotEmpty() && !esente(value)) {
            throw IllegalArgumentException("Codice natura IVA non riconosciuto: $value")
        }
    }

    fun aliquotaCoerente(aliquota: BigDecimal, codice: String?): BigDecimal =
        if (esente(codice)) BigDecimal.ZERO.setScale(2) else aliquota
}
