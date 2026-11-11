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

    fun duplica(document: DocumentoTrasporto) {
        loadAfterSave("DDT duplicato.", ::loadDdt) { repository.duplicaDdt(document.id) }
    }

    fun duplicaCommerciale(document: DocumentoCommerciale) {
        loadAfterSave("Documento duplicato.", ::loadCommerciali) {
            repository.duplicaDocumentoCommerciale(document.id)
        }
    }

    fun generaFattura(document: DocumentoTrasporto) {
        loadAfterSave("Fattura generata dal DDT.", ::loadDdt) {
            repository.generaFatturaDaDdt(document.id)
        }
    }

    fun collegaFattura(document: DocumentoTrasporto, fatturaId: Long) {
        loadAfterSave("Fattura collegata.", ::loadDdt) {
            repository.collegaFatturaDdt(document.id, fatturaId)
        }
    }

    fun scollegaFattura(document: DocumentoTrasporto) {
        loadAfterSave("Fattura scollegata.", ::loadDdt) {
            repository.scollegaFatturaDdt(document.id, document.fatturaId ?: 0L)
        }
    }

    fun creaNotaCredito(
        document: DocumentoTrasporto,
        causale: String,
        note: String,
        righe: List<Pair<Long, java.math.BigDecimal>>
    ) {
        loadAfterSave("Nota di credito creata.", ::loadDdt) {
            repository.creaNotaCreditoDaDdt(document.id, causale, note, righe)
        }
    }

    fun esportaPdfDdt(document: DocumentoTrasporto, onReady: (ByteArray) -> Unit) {
        viewModelScope.launch {
            try {
                onReady(repository.pdfDdt(document.id))
            } catch (exception: Exception) {
                error = exception.message ?: "PDF non disponibile."
            }
        }
    }

    fun esportaExcelCommerciali(onReady: (ByteArray) -> Unit) {
        viewModelScope.launch {
            try {
                onReady(repository.excelCommerciali())
            } catch (exception: Exception) {
                error = exception.message ?: "Excel non disponibile."
            }
        }
    }

    fun esportaExcelFatture(onReady: (ByteArray) -> Unit) {
        viewModelScope.launch {
            try {
                onReady(repository.excelFatture())
            } catch (exception: Exception) {
                error = exception.message ?: "Excel non disponibile."
            }
        }
    }

    fun esportaPdfCommerciale(document: DocumentoCommerciale, onReady: (ByteArray) -> Unit) {
        viewModelScope.launch {
            try {
                onReady(repository.pdfCommerciale(document.id))
            } catch (exception: Exception) {
                error = exception.message ?: "PDF non disponibile."
            }
        }
    }

    fun caricaAllegatoDdt(
        document: DocumentoTrasporto,
        nomeFile: String,
        mime: String,
        bytes: ByteArray
    ) {
        loadAfterSave("Allegato caricato.", ::loadDdt) {
            repository.caricaAllegatoDdt(document.id, nomeFile, mime, bytes)
        }
    }

    fun listaAllegatiDdt(documentId: Long, onReady: (List<com.pmi.fatture.data.api.AllegatoMeta>) -> Unit) {
        viewModelScope.launch {
            try {
                onReady(repository.allegatiDdt(documentId))
            } catch (exception: Exception) {
                error = exception.message ?: "Allegati non disponibili."
            }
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
