package com.pmi.fatture.data.model

import java.time.LocalDate

fun etichettaStato(pagata: Boolean, scadenza: String?, oggi: LocalDate = LocalDate.now()): String {
    if (pagata) return "Pagata"
    val due = scadenza?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() } ?: return "Emessa"
    return when {
        due.isBefore(oggi) -> "Scaduta"
        !due.isAfter(oggi.plusDays(7)) -> "In scadenza"
        else -> "Emessa"
    }
}
