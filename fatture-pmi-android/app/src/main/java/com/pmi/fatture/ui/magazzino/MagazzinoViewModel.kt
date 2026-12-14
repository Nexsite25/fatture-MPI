package com.pmi.fatture.ui.magazzino

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.Giacenza
import kotlinx.coroutines.launch

class MagazzinoViewModel(private val repo: Repository) : ViewModel() {
    val giacenze = mutableStateListOf<Giacenza>()
    var loading by mutableStateOf(false)
    var rebuilding by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var info by mutableStateOf<String?>(null)

    fun load() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                giacenze.clear()
                giacenze.addAll(repo.giacenze())
            } catch (e: Exception) {
                error = e.message ?: "Impossibile caricare le giacenze."
            } finally {
                loading = false
            }
        }
    }

    fun ricostruisci() {
        rebuilding = true
        error = null
        info = null
        viewModelScope.launch {
            try {
                val created = repo.ricostruisciMagazzino()
                info = "Creati $created movimenti da DDT."
                load()
            } catch (e: Exception) {
                error = e.message ?: "Ricostruzione magazzino non riuscita."
            } finally {
                rebuilding = false
            }
        }
    }
}
