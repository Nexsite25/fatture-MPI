package com.pmi.fatture.ui.fatture

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.Fattura
import com.pmi.fatture.data.readBytesCapped
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FattureViewModel(private val repo: Repository) : ViewModel() {
    val fatture = mutableStateListOf<Fattura>()
    var query by mutableStateOf("")
    var dataDa by mutableStateOf("")
    var dataA by mutableStateOf("")
    var oraDa by mutableStateOf("")
    var oraA by mutableStateOf("")
    var stato by mutableStateOf("")
    var ordine by mutableStateOf("emessa_desc")
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var savingPdf by mutableStateOf(false)
    var pdfName by mutableStateOf<String?>(null)
    var pdfContent by mutableStateOf<ByteArray?>(null)
    private var searchJob: Job? = null

    fun onQueryChange(value: String) {
        query = value
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350)
            load()
        }
    }

    fun load() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                fatture.clear()
                fatture.addAll(repo.fatture(
                    query = query,
                    dataDa = dataDa.ifBlank { null },
                    dataA = dataA.ifBlank { null },
                    oraDa = oraDa.ifBlank { null },
                    oraA = oraA.ifBlank { null },
                    stato = stato.ifBlank { null },
                    ordine = ordine
                ))
            } catch (e: Exception) { error = e.message ?: "Impossibile caricare le fatture." }
            finally { loading = false }
        }
    }

    fun applicaFiltri() {
        if (dataDa.isNotBlank() && !validaData(dataDa)
            || dataA.isNotBlank() && !validaData(dataA)) {
            error = "Inserire le date nel formato AAAA-MM-GG."
            return
        }
        val da = dataDa.takeIf { it.isNotBlank() }?.let { java.time.LocalDate.parse(it) }
        val a = dataA.takeIf { it.isNotBlank() }?.let { java.time.LocalDate.parse(it) }
        if (da != null && a != null && da.isAfter(a)) {
            error = "La data iniziale deve precedere quella finale."
            return
        }
        if (oraDa.isNotBlank() && !validaOra(oraDa)
            || oraA.isNotBlank() && !validaOra(oraA)) {
            error = "Inserire le ore nel formato HH:MM."
            return
        }
        val oraInizio = oraDa.takeIf { it.isNotBlank() }?.let { java.time.LocalTime.parse(it) }
        val oraFine = oraA.takeIf { it.isNotBlank() }?.let { java.time.LocalTime.parse(it) }
        if (oraInizio != null && oraFine != null && oraInizio.isAfter(oraFine)) {
            error = "L'ora iniziale deve precedere quella finale."
            return
        }
        error = null
        load()
    }

    fun pulisciFiltri() {
        dataDa = ""
        dataA = ""
        oraDa = ""
        oraA = ""
        stato = ""
        ordine = "emessa_desc"
        query = ""
        load()
    }

    fun cambiaStato(fattura: Fattura) {
        viewModelScope.launch {
            try {
                val nuovoStato = if (fattura.stato == "PAGATA") "EMESSA" else "PAGATA"
                repo.aggiornaStatoFattura(fattura.id, nuovoStato)
                notice = "Stato fattura aggiornato."
                load()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile aggiornare lo stato della fattura."
            }
        }
    }

    fun elimina(fattura: Fattura) {
        viewModelScope.launch {
            try {
                repo.eliminaFattura(fattura.id)
                notice = "Fattura eliminata."
                load()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile eliminare la fattura."
            }
        }
    }

    fun inviaEmail(fattura: Fattura) {
        viewModelScope.launch {
            try {
                repo.inviaFatturaEmail(fattura.id)
                notice = "Fattura inviata all'indirizzo email del cliente."
            } catch (e: Exception) {
                error = e.message ?: "Invio email non riuscito."
            }
        }
    }

    fun preparaPdf(fattura: Fattura) {
        savingPdf = true
        error = null
        viewModelScope.launch {
            try {
                pdfContent = repo.pdfFattura(fattura.id).readBytesCapped()
                pdfName = "${fattura.numeroFormattato}.pdf"
            } catch (e: Exception) {
                error = e.message ?: "Impossibile scaricare il PDF."
            } finally {
                savingPdf = false
            }
        }
    }

    fun consumaPdf() {
        pdfContent = null
        pdfName = null
    }

    private fun validaData(value: String): Boolean =
        runCatching { java.time.LocalDate.parse(value) }.isSuccess

    private fun validaOra(value: String): Boolean =
        runCatching { java.time.LocalTime.parse(value) }.isSuccess
}
