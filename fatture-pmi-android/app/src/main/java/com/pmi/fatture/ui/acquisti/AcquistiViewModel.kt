package com.pmi.fatture.ui.acquisti

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.DocumentoFornitore
import com.pmi.fatture.data.model.Fornitore
import com.pmi.fatture.data.model.RigaFatturaFornitore
import java.math.BigDecimal
import kotlinx.coroutines.launch

class AcquistiViewModel(private val repo: Repository) : ViewModel() {
    val documenti = mutableStateListOf<DocumentoFornitore>()
    val fornitori = mutableStateListOf<Fornitore>()
    var filtroStato by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)

    fun load() {
        loading = true
        error = null
        viewModelScope.launch {
            try {
                documenti.clear()
                documenti.addAll(repo.acquisti(null).filter { filtroStato == null || it.stato == filtroStato })
                fornitori.clear()
                fornitori.addAll(repo.fornitori())
            } catch (e: Exception) { error = e.message }
            finally { loading = false }
        }
    }

    fun save(invoice: DocumentoFornitore) {
        viewModelScope.launch {
            try {
                repo.salvaAcquisto(invoice)
                notice = "Fattura fornitore salvata."
                load()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile salvare la fattura fornitore."
            }
        }
    }

    fun righeDaCampi(
        descrizioni: List<String>,
        quantita: List<String>,
        prezzi: List<String>,
        sconti: List<String>,
        aliquote: List<String>
    ): List<RigaFatturaFornitore>? {
        if (descrizioni.isEmpty() || descrizioni.size != quantita.size
            || descrizioni.size != prezzi.size || descrizioni.size != sconti.size
            || descrizioni.size != aliquote.size
        ) return null
        val rows = descrizioni.indices.map { index ->
            val qty = quantita[index].toBigDecimalOrNull() ?: return null
            val price = prezzi[index].toBigDecimalOrNull() ?: return null
            val discount = sconti[index].toBigDecimalOrNull() ?: return null
            val vat = aliquote[index].toBigDecimalOrNull() ?: return null
            if (descrizioni[index].isBlank() || qty.signum() <= 0 || price.signum() < 0
                || discount < BigDecimal.ZERO || discount > BigDecimal("100")
                || vat < BigDecimal.ZERO || vat > BigDecimal("100")
            ) return null
            RigaFatturaFornitore(
                descrizione = descrizioni[index].trim(),
                quantita = qty,
                prezzoUnitario = price,
                scontoPercentuale = discount,
                aliquotaIva = vat
            )
        }
        return rows
    }

    fun setPaid(invoice: DocumentoFornitore, paid: Boolean) {
        viewModelScope.launch {
            try {
                repo.aggiornaPagamentoAcquisto(invoice.id, paid)
                notice = if (paid) "Fattura fornitore segnata come pagata."
                    else "Fattura fornitore riaperta."
                load()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile aggiornare il pagamento."
            }
        }
    }

    fun delete(invoice: DocumentoFornitore) {
        viewModelScope.launch {
            try {
                repo.eliminaAcquisto(invoice.id)
                notice = "Fattura fornitore eliminata."
                load()
            } catch (e: Exception) {
                error = e.message ?: "Impossibile eliminare la fattura fornitore."
            }
        }
    }
}
