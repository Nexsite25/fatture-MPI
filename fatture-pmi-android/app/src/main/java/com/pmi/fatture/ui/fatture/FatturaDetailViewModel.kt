package com.pmi.fatture.ui.fatture

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.Fattura
import com.pmi.fatture.data.readBytesCapped
import kotlinx.coroutines.launch

class FatturaDetailViewModel(private val repo: Repository, private val fatturaId: Long) : ViewModel() {
    var fattura by mutableStateOf<Fattura?>(null)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)
    var savingPdf by mutableStateOf(false)
    var pdfName by mutableStateOf<String?>(null)
    var pdfContent by mutableStateOf<ByteArray?>(null)
    var isRemote by mutableStateOf(false)

    fun load() {
        viewModelScope.launch {
            try {
                isRemote = !repo.isLocalMode()
                fattura = repo.fattura(fatturaId)
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    fun cambiaStato() {
        val current = fattura ?: return
        viewModelScope.launch {
            try {
                val nuovo = if (current.stato == "PAGATA") "EMESSA" else "PAGATA"
                fattura = repo.aggiornaStatoFattura(current.id, nuovo)
                notice = "Stato fattura aggiornato."
            } catch (e: Exception) {
                error = e.message ?: "Impossibile aggiornare lo stato della fattura."
            }
        }
    }

    fun inviaEmail() {
        viewModelScope.launch {
            try {
                repo.inviaFatturaEmail(fatturaId)
                notice = "Fattura inviata all'indirizzo email del cliente."
            } catch (e: Exception) {
                error = e.message ?: "Invio email non riuscito."
            }
        }
    }

    fun preparaPdf() {
        savingPdf = true
        error = null
        viewModelScope.launch {
            try {
                pdfContent = repo.pdfFattura(fatturaId).readBytesCapped()
                pdfName = "${fattura?.numeroFormattato ?: "fattura"}.pdf"
            } catch (e: Exception) {
                error = e.message ?: "Impossibile scaricare il PDF."
            } finally {
                savingPdf = false
            }
        }
    }

    fun preparaFatturaPa() {
        savingPdf = true
        error = null
        viewModelScope.launch {
            try {
                pdfContent = repo.pdfFatturaPa(fatturaId).readBytesCapped()
                pdfName = "${fattura?.numeroFormattato ?: "fattura"}-PA.xml"
            } catch (e: Exception) {
                error = e.message ?: "Impossibile scaricare la FatturaPA."
            } finally {
                savingPdf = false
            }
        }
    }

    fun consumaPdf() {
        pdfContent = null
        pdfName = null
    }
}
