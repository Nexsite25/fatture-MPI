package com.pmi.fatture.data.model

import java.math.BigDecimal

/** Port essenziale di FatturaPaValidator (desktop) per anteprima/locale. */
object FatturaPaValidation {

    fun validate(
        fattura: Fattura,
        cliente: Cliente?,
        azienda: AziendaSettings?
    ): List<String> {
        val errors = mutableListOf<String>()
        if (azienda == null) {
            errors += "Profilo aziendale non disponibile."
            return errors
        }
        if (azienda.piva.isBlank()) {
            errors += "Impostare Partita IVA dell'azienda."
        }
        if (azienda.indirizzo.isBlank() || azienda.cap.isBlank()
            || azienda.citta.isBlank() || azienda.provincia.isBlank()
        ) {
            errors += "Completare indirizzo, CAP, città e provincia dell'azienda."
        }
        if (cliente == null) {
            errors += "Cliente della fattura non trovato."
            return errors
        }
        if (cliente.ragioneSociale.isBlank()) {
            errors += "Ragione sociale del cliente obbligatoria."
        }
        if (cliente.piva.isBlank() && cliente.cf.isBlank()) {
            errors += "Il cliente deve avere Partita IVA o Codice fiscale."
        }
        if (cliente.indirizzo.isBlank() || cliente.cap.isBlank()
            || cliente.citta.isBlank() || cliente.provincia.isBlank()
        ) {
            errors += "Completare indirizzo, CAP, città e provincia del cliente."
        }
        val codice = cliente.codiceDestinatario.ifBlank {
            if (cliente.pec.isNotBlank()) "0000000" else ""
        }
        if (codice.isBlank()) {
            errors += "Impostare il codice destinatario SDI oppure la PEC del cliente."
        } else if (codice.length != 7) {
            errors += "Il codice destinatario SDI deve avere 7 caratteri."
        }
        if (fattura.righe.isEmpty()) {
            errors += "La fattura deve contenere almeno una riga."
        } else {
            fattura.righe.forEachIndexed { index, riga ->
                val n = index + 1
                if (riga.descrizione.isBlank()) {
                    errors += "Riga $n: descrizione obbligatoria."
                }
                if (riga.aliquotaIva.compareTo(BigDecimal.ZERO) == 0 && riga.naturaIva.isBlank()) {
                    errors += "Riga $n: aliquota 0% richiede una natura IVA."
                }
            }
        }
        return errors
    }
}
