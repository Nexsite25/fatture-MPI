package com.pmi.fatture.ui.fatture

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.Fattura
import com.pmi.fatture.data.model.FatturaRequest
import com.pmi.fatture.data.model.RigaFatturaRequest
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

class FatturaDetailViewModel(private val repo: Repository, private val fatturaId: Long) : ViewModel() {
    var fattura by mutableStateOf<Fattura?>(null)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var duplicating by mutableStateOf(false)

    fun load() {
        viewModelScope.launch {
            try { fattura = repo.fattura(fatturaId) }
            catch (e: Exception) { error = e.message }
        }
    }

    fun duplica() {
        val current = fattura ?: return
        duplicating = true
        error = null
        viewModelScope.launch {
            try {
                val issued = runCatching { LocalDate.parse(current.data) }.getOrNull()
                val due = current.dataScadenza?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
                val scadenza = if (issued != null && due != null) {
                    LocalDate.now().plusDays(ChronoUnit.DAYS.between(issued, due).coerceAtLeast(0)).toString()
                } else null
                val created = repo.creaFattura(FatturaRequest(
                    clienteId = current.clienteId,
                    data = LocalDate.now().toString(),
                    pagamento = current.pagamento,
                    note = current.note,
                    dataScadenza = scadenza,
                    righe = current.righe.map {
                        RigaFatturaRequest(
                            it.descrizione, it.quantita, it.prezzoUnitario,
                            it.scontoPercentuale, it.aliquotaIva, it.naturaIva
                        )
                    }
                ))
                notice = "Creata la copia ${created.numeroFormattato}."
            } catch (e: Exception) {
                error = e.message ?: "Impossibile duplicare la fattura."
            } finally {
                duplicating = false
            }
        }
    }
}
