package com.pmi.fatture.ui.importa

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import kotlinx.coroutines.launch
import java.io.File

class ImportaViewModel(private val repository: Repository) : ViewModel() {
    var loading by mutableStateOf(false)
        private set
    var esito by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var dettagli by mutableStateOf<List<String>>(emptyList())
        private set

    fun importa(file: File) {
        loading = true
        error = null
        esito = null
        dettagli = emptyList()
        viewModelScope.launch {
            try {
                val result = repository.importaDump(file)
                esito = "Importati ${result.imported}, saltati ${result.skipped}."
                dettagli = result.messages
            } catch (e: Exception) {
                error = e.message ?: "Importazione non riuscita."
            } finally {
                loading = false
            }
        }
    }

    fun importaLocale(type: String, text: String) {
        loading = true
        error = null
        esito = null
        dettagli = emptyList()
        viewModelScope.launch {
            try {
                val result = repository.importaCsvLocal(type, text)
                esito = "Importati ${result.imported}, saltati ${result.skipped}."
                dettagli = result.messages
            } catch (e: Exception) {
                error = e.message ?: "Importazione locale non riuscita."
            } finally {
                loading = false
            }
        }
    }
}
