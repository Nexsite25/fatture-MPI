package com.pmi.fatture.ui.clienti

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.Cliente
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ClientiViewModel(private val repo: Repository) : ViewModel() {
    val clienti = mutableStateListOf<Cliente>()
    var query by mutableStateOf("")
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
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
        viewModelScope.launch {
            try {
                clienti.clear()
                clienti.addAll(repo.clienti(query))
            } catch (e: Exception) { error = e.message }
            finally { loading = false }
        }
    }

    fun salva(c: Cliente, onDone: () -> Unit) {
        error = null
        viewModelScope.launch {
            try { repo.salvaCliente(c); load(); onDone() }
            catch (e: Exception) { error = e.message ?: "Impossibile salvare il cliente." }
        }
    }

    fun elimina(id: Long) {
        error = null
        viewModelScope.launch {
            try {
                repo.eliminaCliente(id)
                load()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile eliminare il cliente. Potrebbero esserci fatture collegate."
            }
        }
    }
}
