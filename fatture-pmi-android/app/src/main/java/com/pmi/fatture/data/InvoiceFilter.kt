package com.pmi.fatture.data

import com.pmi.fatture.data.model.Fattura
import java.time.LocalDateTime
import java.time.LocalTime

object InvoiceFilter {
    fun filter(
        invoices: List<Fattura>,
        query: String,
        dataDa: String?,
        dataA: String?,
        oraDa: String?,
        oraA: String?,
        stato: String?,
        ordine: String?
    ): List<Fattura> {
        val filtered = invoices.asSequence()
            .filter {
                query.isBlank() || it.clienteDenominazione.contains(query.trim(), true)
                    || it.numeroFormattato.contains(query.trim(), true)
            }
            .filter { dataDa == null || it.data >= dataDa }
            .filter { dataA == null || it.data <= dataA }
            .filter { stato.isNullOrBlank() || it.stato == stato }
            .filter { fattura ->
                val time = fattura.emessaIl?.let(::parseDateTime)?.toLocalTime()
                val afterStart = oraDa?.let { time == null || time >= LocalTime.parse(it) } ?: true
                val beforeEnd = oraA?.let { time == null || time <= LocalTime.parse(it) } ?: true
                afterStart && beforeEnd
            }
            .toList()

        return when (ordine) {
            "emessa_asc" -> filtered.sortedWith(compareBy<Fattura> { it.data }.thenBy { it.numero })
            "importo_asc" -> filtered.sortedBy { it.totale }
            "importo_desc" -> filtered.sortedByDescending { it.totale }
            "priorita_incasso" -> filtered.sortedWith(
                compareBy<Fattura> { it.stato == "PAGATA" }.thenBy { it.data }.thenBy { it.numero }
            )
            else -> filtered.sortedWith(
                compareByDescending<Fattura> { it.data }.thenByDescending { it.numero }
            )
        }
    }

    private fun parseDateTime(value: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(value) }.getOrNull()
}
