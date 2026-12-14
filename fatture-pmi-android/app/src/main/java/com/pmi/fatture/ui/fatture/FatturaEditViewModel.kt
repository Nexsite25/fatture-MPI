package com.pmi.fatture.ui.fatture

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pmi.fatture.data.Repository
import com.pmi.fatture.data.model.Cliente
import com.pmi.fatture.data.model.Fattura
import com.pmi.fatture.data.model.FatturaRequest
import com.pmi.fatture.data.model.Prodotto
import com.pmi.fatture.data.model.RigaFattura
import com.pmi.fatture.data.model.RigaFatturaRequest
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

class FatturaEditViewModel(private val repo: Repository) : ViewModel() {

    val clienti = mutableStateListOf<Cliente>()
    val prodotti = mutableStateListOf<Prodotto>()
    val righe = mutableStateListOf<RigaFattura>()

    var clienteSelezionato by mutableStateOf<Cliente?>(null)
    var ricercaCliente by mutableStateOf("")
    var data by mutableStateOf(LocalDate.now().toString())
    var pagamento by mutableStateOf("Bonifico bancario 30 giorni data fattura")
    var ivaDefault by mutableStateOf(BigDecimal("22"))
    var note by mutableStateOf("")
    var loading by mutableStateOf(false)
    var saving by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var savedFatturaId by mutableStateOf<Long?>(null)

    val imponibile: BigDecimal get() = righe.fold(BigDecimal.ZERO) { a, r -> a.add(r.imponibile) }
    val iva: BigDecimal get() = righe.fold(BigDecimal.ZERO) { a, r -> a.add(r.iva) }
    val totale: BigDecimal get() = imponibile.add(iva)

    fun load() {
        viewModelScope.launch {
            try {
                clienti.clear(); clienti.addAll(repo.clienti())
                prodotti.clear(); prodotti.addAll(repo.prodotti())
                val settings = repo.impostazioniAzienda()
                pagamento = settings.pagamentoDefault.ifBlank { pagamento }
                ivaDefault = settings.ivaDefault
            } catch (e: Exception) { error = e.message }
        }
    }

    fun filtraClienti(): List<Cliente> =
        if (ricercaCliente.isBlank()) clienti.take(50)
        else clienti.filter { it.ragioneSociale.contains(ricercaCliente, true) }.take(50)

    fun aggiungiRigaDaProdotto(p: Prodotto) {
        righe.add(RigaFattura(
            descrizione = p.descrizione,
            quantita = BigDecimal.ONE,
            prezzoUnitario = p.prezzo,
            aliquotaIva = ivaDefault
        ))
    }

    fun aggiornaRiga(index: Int, r: RigaFattura) { righe[index] = r }
    fun rimuoviRiga(index: Int) { righe.removeAt(index) }

    /** Snapshot bozza per anteprima pre-salvataggio. */
    fun buildBozza(): Fattura? {
        val c = clienteSelezionato ?: return null
        if (righe.isEmpty()) return null
        val year = runCatching { LocalDate.parse(data).year }.getOrElse { LocalDate.now().year }
        return Fattura(
            numero = 1,
            anno = year,
            data = data,
            clienteId = c.id,
            clienteDenominazione = c.ragioneSociale,
            stato = "EMESSA",
            statoFe = "BOZZA",
            pagamento = pagamento.trim(),
            note = note.trim(),
            imponibile = imponibile,
            iva = iva,
            totale = totale,
            righe = righe.toList()
        )
    }

    fun salva() {
        val c = clienteSelezionato
        when {
            c == null -> { error = "Selezionare un cliente"; return }
            righe.isEmpty() -> { error = "Aggiungere almeno una riga"; return }
            pagamento.length > 100 -> { error = "La modalità di pagamento non può superare 100 caratteri"; return }
            note.length > 500 -> { error = "Le note non possono superare 500 caratteri"; return }
            righe.any { it.descrizione.isBlank() || it.descrizione.length > 300 } -> {
                error = "Ogni riga deve avere una descrizione di massimo 300 caratteri"; return
            }
            righe.any {
                it.quantita.signum() <= 0 || it.prezzoUnitario.signum() < 0
                    || it.scontoPercentuale.signum() < 0
                    || it.scontoPercentuale > BigDecimal("100")
                    || it.aliquotaIva.signum() < 0
            } -> { error = "Controllare quantità, prezzo, sconto (0–100%) e IVA"; return }
            else -> try { LocalDate.parse(data) }
                catch (e: Exception) { error = "Data non valida (aaaa-mm-gg)"; return }
        }
        saving = true
        error = null
        viewModelScope.launch {
            try {
                val req = FatturaRequest(
                    clienteId = c!!.id, data = data.trim(),
                    pagamento = pagamento.trim(), note = note.trim(),
                    righe = righe.map {
                        RigaFatturaRequest(
                            it.descrizione, it.quantita, it.prezzoUnitario,
                            it.scontoPercentuale, it.aliquotaIva, it.naturaIva
                        )
                    }
                )
                val f = repo.creaFattura(req)
                savedFatturaId = f.id
            } catch (e: Exception) { error = e.message }
            finally { saving = false }
        }
    }
}
