package com.pmi.fatture.ui.fatture

import com.pmi.fatture.data.model.Fattura

/** Bozza pre-salvataggio per la route di anteprima (id = -1). */
object InvoicePreviewDraftStore {
    @Volatile
    var draft: Fattura? = null

    fun take(): Fattura? {
        val value = draft
        draft = null
        return value
    }
}
