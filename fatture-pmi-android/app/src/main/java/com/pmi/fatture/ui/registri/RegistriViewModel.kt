package com.pmi.fatture.ui.registri

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.DocumentoCommerciale
import com.pmi.fatture.data.model.DocumentoTrasporto
import com.pmi.fatture.data.model.RiepilogoIva
import com.pmi.fatture.data.model.VersamentoIva
import kotlinx.coroutines.launch
import java.time.LocalDate

class RegistriViewModel(private val repository: Repository) : ViewModel() {
    val documentiCommerciali = mutableStateListOf<DocumentoCommerciale>()
    val ddt = mutableStateListOf<DocumentoTrasporto>()
    val versamenti = mutableStateListOf<VersamentoIva>()
    val riepilogoIva = mutableStateListOf<RiepilogoIva>()
    var anno by mutableStateOf(LocalDate.now().year)
    var periodoIva by mutableStateOf("MENSILE")
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)

    fun loadCommerciali() {
        load { documentiCommerciali.replaceCommerciali(repository.documentiCommerciali()) }
    }

    fun loadDdt() {
        load { ddt.replaceDdt(repository.ddt()) }
    }

    fun loadIva() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                versamenti.replaceVersamenti(repository.versamentiIva(anno))
                riepilogoIva.replaceRiepilogo(repository.riepilogoIva(anno, periodoIva))
            } catch (exception: Exception) {
                error = exception.message ?: "Impossibile caricare i dati IVA."
            } finally {
                loading = false
            }
        }
    }

    fun save(document: DocumentoCommerciale) {
        loadAfterSave("Documento salvato.", ::loadCommerciali) {
            val prepared = if (document.id == 0L) {
                val year = LocalDate.parse(document.data).year
                document.copy(
                    anno = year,
                    numero = (documentiCommerciali.asSequence()
                        .filter {
                            it.categoria == document.categoria && it.tipo == document.tipo
                                    && it.serie == document.serie && it.anno == year
                        }
                        .maxOfOrNull { it.numero } ?: 0) + 1
                )
            } else document
            repository.salvaDocumentoCommerciale(prepared)
        }
    }

    fun delete(document: DocumentoCommerciale) {
        loadAfterSave("Documento eliminato.", ::loadCommerciali) {
            repository.eliminaDocumentoCommerciale(document.id)
        }
    }

    fun convert(document: DocumentoCommerciale, target: String, details: Map<String, String> = emptyMap()) {
        viewModelScope.launch {
            loading = true
            error = null
            try {
                repository.convertiDocumentoCommerciale(document.id, target, details)
                notice = "Documento convertito."
                documentiCommerciali.replaceCommerciali(repository.documentiCommerciali())
            } catch (exception: Exception) {
                error = exception.message ?: "Conversione non riuscita."
            } finally {
                loading = false
            }
        }
    }

    fun save(document: DocumentoTrasporto) {
        loadAfterSave("Documento di trasporto salvato.", ::loadDdt) {
            val prepared = if (document.id == 0L) {
                val year = LocalDate.parse(document.data).year
                document.copy(
                    anno = year,
                    numero = (ddt.asSequence()
                        .filter {
                            it.tipo == document.tipo && it.serie == document.serie && it.anno == year
                        }
                        .maxOfOrNull { it.numero } ?: 0) + 1
                )
            } else document
            repository.salvaDdt(prepared)
        }
    }

    fun delete(document: DocumentoTrasporto) {
        loadAfterSave("Documento di trasporto eliminato.", ::loadDdt) {
            repository.eliminaDdt(document.id)
        }
    }

    fun save(payment: VersamentoIva) {
        loadAfterSave("Versamento IVA salvato.", ::loadIva) {
            repository.salvaVersamentoIva(payment)
        }
    }

    fun delete(payment: VersamentoIva) {
        loadAfterSave("Versamento IVA eliminato.", ::loadIva) {
            repository.eliminaVersamentoIva(payment.id)
        }
    }

    private fun load(action: suspend () -> Unit) {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                action()
            } catch (exception: Exception) {
                error = exception.message ?: "Impossibile caricare i dati."
            } finally {
                loading = false
            }
        }
    }

    private fun loadAfterSave(message: String, refresh: () -> Unit, action: suspend () -> Any?) {
        viewModelScope.launch {
            try {
                action()
                notice = message
                refresh()
            } catch (exception: Exception) {
                error = exception.message ?: "Operazione non riuscita."
            }
        }
    }

    private suspend fun MutableList<DocumentoCommerciale>.replaceCommerciali(values: List<DocumentoCommerciale>) {
        clear()
        addAll(values)
    }

    private suspend fun MutableList<DocumentoTrasporto>.replaceDdt(values: List<DocumentoTrasporto>) {
        clear()
        addAll(values)
    }

    private suspend fun MutableList<VersamentoIva>.replaceVersamenti(values: List<VersamentoIva>) {
        clear()
        addAll(values)
    }

    private suspend fun MutableList<RiepilogoIva>.replaceRiepilogo(values: List<RiepilogoIva>) {
        clear()
        addAll(values)
    }
}
