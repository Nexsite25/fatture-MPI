package com.pmi.fatture.ui.fatture

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.Fattura
import kotlinx.coroutines.launch

class InvoicePreviewViewModel(
    private val repo: Repository,
    private val fatturaId: Long,
    private val draftOverride: Fattura? = null
) : ViewModel() {

    var html by mutableStateOf<String?>(null)
    var errors by mutableStateOf<List<String>>(emptyList())
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var title by mutableStateOf("Anteprima fattura")

    fun load() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                val draft = when {
                    draftOverride != null -> draftOverride
                    fatturaId < 0 -> InvoicePreviewDraftStore.take()
                        ?: error("Nessuna bozza da anteprima.")
                    else -> repo.fattura(fatturaId)
                }
                title = if (draft.id > 0) draft.numeroFormattato else "Anteprima bozza"
                val preview = repo.previewFattura(draft)
                html = preview.html
                errors = preview.errors
            } catch (e: Exception) {
                error = e.message ?: "Impossibile generare l'anteprima."
            } finally {
                loading = false
            }
        }
    }
}
