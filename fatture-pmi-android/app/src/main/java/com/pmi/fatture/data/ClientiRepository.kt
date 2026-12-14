package com.pmi.fatture.data

import com.pmi.fatture.data.api.ApiService
import com.pmi.fatture.data.local.ClienteEntity
import com.pmi.fatture.data.local.LocalDao
import com.pmi.fatture.data.model.Cliente

/**
 * Accesso clienti isolato dal facade [Repository].
 * Locale: Room; remoto: API REST.
 */
class ClientiRepository(
    private val dao: LocalDao,
    private val isLocal: suspend () -> Boolean,
    private val api: suspend () -> ApiService
) {
    suspend fun list(query: String = ""): List<Cliente> =
        if (isLocal()) {
            dao.clienti().asSequence()
                .map { it.toModel() }
                .filter {
                    query.isBlank() ||
                        it.ragioneSociale.contains(query, true) ||
                        it.piva.contains(query, true) ||
                        it.cf.contains(query, true)
                }
                .toList()
        } else {
            api().getClienti().filter {
                query.isBlank() ||
                    it.ragioneSociale.contains(query, true) ||
                    it.piva.contains(query, true) ||
                    it.cf.contains(query, true)
            }
        }

    suspend fun get(id: Long): Cliente =
        if (isLocal()) {
            dao.cliente(id)?.toModel() ?: error("Il cliente salvato non è stato trovato.")
        } else {
            api().getClienti().firstOrNull { it.id == id }
                ?: error("Cliente non trovato sul server.")
        }

    private fun ClienteEntity.toModel() = Cliente(
        id = id,
        ragioneSociale = ragioneSociale,
        piva = piva,
        cf = cf,
        indirizzo = indirizzo,
        cap = cap,
        citta = citta,
        provincia = provincia,
        email = email,
        telefono = telefono,
        pec = pec,
        codiceDestinatario = codiceDestinatario,
        nazione = nazione
    )
}
