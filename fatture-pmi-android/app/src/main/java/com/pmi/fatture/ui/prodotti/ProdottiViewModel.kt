package com.pmi.fatture.ui.prodotti

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.Prodotto
import kotlinx.coroutines.launch

class ProdottiViewModel(private val repo: Repository) : ViewModel() {
    val prodotti = mutableStateListOf<Prodotto>()
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    fun load() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                prodotti.clear()
                prodotti.addAll(repo.prodotti())
            } catch (e: Exception) { error = e.message }
            finally { loading = false }
        }
    }

    fun salva(prodotto: Prodotto, onDone: () -> Unit) {
        error = null
        viewModelScope.launch {
            try {
                repo.salvaProdotto(prodotto)
                load()
                onDone()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile salvare il prodotto."
            }
        }
    }

    fun elimina(prodotto: Prodotto) {
        error = null
        viewModelScope.launch {
            try {
                repo.eliminaProdotto(prodotto.id)
                load()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile eliminare il prodotto."
            }
        }
    }
}
