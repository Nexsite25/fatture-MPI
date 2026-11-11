package com.pmi.fatture.ui.fornitori

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.Fornitore
import kotlinx.coroutines.launch

class FornitoriViewModel(private val repository: Repository) : ViewModel() {
    val fornitori = mutableStateListOf<Fornitore>()
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)

    fun load() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                fornitori.clear()
                fornitori.addAll(repository.fornitori())
            } catch (exception: Exception) {
                error = exception.message ?: "Impossibile caricare i fornitori."
            } finally {
                loading = false
            }
        }
    }

    fun save(fornitore: Fornitore) {
        if (fornitore.ragioneSociale.isBlank()) {
            error = "La ragione sociale del fornitore è obbligatoria."
            return
        }
        viewModelScope.launch {
            try {
                repository.salvaFornitore(fornitore)
                notice = "Fornitore salvato."
                load()
            } catch (exception: Exception) {
                error = exception.message ?: "Impossibile salvare il fornitore."
            }
        }
    }

    fun delete(fornitore: Fornitore) {
        viewModelScope.launch {
            try {
                repository.eliminaFornitore(fornitore.id)
                notice = "Fornitore eliminato."
                load()
            } catch (exception: Exception) {
                error = exception.message ?: "Impossibile eliminare il fornitore."
            }
        }
    }
}
