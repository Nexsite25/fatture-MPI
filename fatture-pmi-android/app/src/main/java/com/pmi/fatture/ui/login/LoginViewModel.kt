package com.pmi.fatture.ui.login

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.api.RemoteServerUrl
import kotlinx.coroutines.launch

class LoginViewModel(private val repo: Repository) : ViewModel() {

    var baseUrl by mutableStateOf("https://api.tua-azienda.it/")
    var apiToken by mutableStateOf("")
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun login() {
        if (apiToken.isBlank()) {
            error = "Inserire il token API configurato nel gestionale desktop."
            return
        }
        if (apiToken.trim().length < 32) {
            error = "Il token API deve contenere almeno 32 caratteri."
            return
        }
        val normalizedUrl = try {
            RemoteServerUrl.normalize(baseUrl)
        } catch (e: IllegalArgumentException) {
            error = e.message ?: "Indirizzo server non valido."
            return
        }
        loading = true
        error = null
        viewModelScope.launch {
            try {
                repo.login(normalizedUrl, apiToken.trim())
            } catch (e: Exception) {
                error = "Connessione al server non riuscita: ${e.message ?: "errore di rete"}"
            } finally {
                loading = false
            }
        }
    }

    fun useLocal(onReady: () -> Unit) {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                repo.startLocalMode()
                onReady()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile creare o aprire il database locale."
            } finally {
                loading = false
            }
        }
    }
}
