package com.pmi.fatture.data.model

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal
import java.time.LocalDate

// --- Clienti ---
data class Cliente(
    val id: Long = 0,
    val ragioneSociale: String = "",
    val piva: String = "",
    val cf: String = "",
    val indirizzo: String = "",
    val cap: String = "",
    val citta: String = "",
    val provincia: String = "",
    val email: String = "",
    val telefono: String = ""
)

// --- Prodotti ---
data class Prodotto(
    val id: Long = 0,
    val codice: String = "",
    val descrizione: String = "",
    val prezzo: BigDecimal = BigDecimal.ZERO,
    val unitaMisura: String = "pz",
    val attivo: Boolean = true
)

// --- Fatture ---
data class RigaFattura(
    val id: Long = 0,
    val descrizione: String = "",
    val quantita: BigDecimal = BigDecimal.ONE,
    val prezzoUnitario: BigDecimal = BigDecimal.ZERO,
    val scontoPercentuale: BigDecimal = BigDecimal.ZERO,
    val aliquotaIva: BigDecimal = BigDecimal("22"),
    val naturaIva: String = ""
) {
    val imponibile: BigDecimal
        get() = prezzoUnitario.multiply(quantita)
            .multiply(BigDecimal.ONE.subtract(scontoPercentuale.divide(BigDecimal("100"))))
            .setScale(2, java.math.RoundingMode.HALF_UP)

    val iva: BigDecimal
        get() = if (NaturaIva.esente(naturaIva)) BigDecimal.ZERO.setScale(2) else
            imponibile.multiply(aliquotaIva)
                .divide(BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP)
}

data class Fattura(
    val id: Long = 0,
    val numero: Int = 0,
    val anno: Int = 0,
    val data: String = "",
    val emessaIl: String? = null,
    val pagataIl: String? = null,
    val clienteId: Long = 0,
    val clienteDenominazione: String = "",
    val stato: String = "EMESSA",
    val pagamento: String = "",
    val note: String = "",
    val imponibile: BigDecimal = BigDecimal.ZERO,
    val iva: BigDecimal = BigDecimal.ZERO,
    val totale: BigDecimal = BigDecimal.ZERO,
    val righe: List<RigaFattura> = emptyList(),
    val dataScadenza: String? = null
) {
    val numeroFormattato: String
        get() {
            val progressivo = if (numero < 10) "%02d".format(numero) else "%03d".format(numero)
            return "FT-$anno-$progressivo"
        }
}

data class RigaFatturaRequest(
    val descrizione: String,
    val quantita: BigDecimal,
    val prezzoUnitario: BigDecimal,
    val scontoPercentuale: BigDecimal,
    val aliquotaIva: BigDecimal,
    val naturaIva: String = ""
)

data class FatturaRequest(
    val clienteId: Long,
    val data: String,
    val pagamento: String,
    val note: String,
    val righe: List<RigaFatturaRequest>,
    val dataScadenza: String? = null
)

// --- Acquisti ---
data class DocumentoFornitore(
    val id: Long = 0,
    val fornitoreId: Long = 0,
    @SerializedName("fornitore") val fornitoreNome: String = "",
    val tipo: String = "",
    val tipoAcquisto: String = "",
    val numero: String = "",
    val data: String = "",
    @SerializedName("dataScadenza") val scadenza: String? = null,
    val pagataIl: String? = null,
    val note: String = "",
    val metodoPagamento: String = "",
    val metodoPagamentoDettaglio: String = "",
    val importoPrevisto: BigDecimal? = null,
    val riferimentoOrdineLavoro: String = "",
    val statoFatturazione: String = "",
    val righe: List<RigaFatturaFornitore> = emptyList(),
    val totale: BigDecimal = BigDecimal.ZERO
) {
    val tipoRegistrato: String
        get() = when {
            tipoAcquisto.isNotBlank() -> tipoAcquisto
            tipo.equals("FATTURA", true) || tipo.isBlank() -> "FATTURA_EFFETTIVA"
            else -> tipo
        }
    val imponibile: BigDecimal
        get() = righe.fold(BigDecimal.ZERO) { total, row -> total.add(row.imponibileRiga) }
    val iva: BigDecimal
        get() = righe.fold(BigDecimal.ZERO) { total, row -> total.add(row.iva) }
    val stato: String
        get() = if (pagataIl != null) "PAGATA" else "DA_PAGARE"
}

data class RigaFatturaFornitore(
    val id: Long = 0,
    val fatturaId: Long = 0,
    val descrizione: String = "",
    val quantita: BigDecimal = BigDecimal.ONE,
    val prezzoUnitario: BigDecimal = BigDecimal.ZERO,
    val scontoPercentuale: BigDecimal = BigDecimal.ZERO,
    val aliquotaIva: BigDecimal = BigDecimal("22"),
    val naturaIva: String = ""
) {
    val imponibileRiga: BigDecimal
        get() = quantita.multiply(prezzoUnitario)
            .multiply(BigDecimal.ONE.subtract(scontoPercentuale.divide(BigDecimal("100"))))
            .setScale(2, java.math.RoundingMode.HALF_UP)
    val iva: BigDecimal
        get() = if (NaturaIva.esente(naturaIva)) BigDecimal.ZERO.setScale(2) else
            imponibileRiga.multiply(aliquotaIva)
                .divide(BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP)
    }

data class FatturaFornitoreRequest(
    val fornitoreId: Long,
    val numero: String,
    val data: String,
    val totale: BigDecimal,
    val note: String,
    val metodoPagamento: String,
    val dataScadenza: String?,
    val righe: List<RigaFatturaFornitore>,
    val tipoAcquisto: String = "FATTURA_EFFETTIVA",
    val importoPrevisto: BigDecimal? = null,
    val riferimentoOrdineLavoro: String = "",
    val metodoPagamentoDettaglio: String = "",
    val statoFatturazione: String = "FATTURATO"
)

data class Fornitore(
    val id: Long = 0,
    val ragioneSociale: String = "",
    val piva: String = "",
    val cf: String = "",
    val indirizzo: String = "",
    val cap: String = "",
    val citta: String = "",
    val provincia: String = "",
    val email: String = "",
    val telefono: String = ""
)

data class DocumentoCommerciale(
    val id: Long = 0,
    val categoria: String = "PREVENTIVO",
    val tipo: String = "VENDITA",
    val serie: String = "",
    val numero: Int = 0,
    val anno: Int = 0,
    val data: String = "",
    val consegna: String? = null,
    val validoFinoAl: String? = null,
    val controparteId: Long = 0,
    val controparte: String = "",
    val oggetto: String = "",
    val riferimento: String = "",
    val stato: String = "BOZZA",
    val evaso: Boolean = false,
    val note: String = "",
    val conversione: String = "",
    val documentoConvertitoId: Long? = null,
    val ddtCreato: Boolean = false,
    val fatturaVenditaCreata: Boolean = false,
    val fatturaFornitoreRegistrata: Boolean = false,
    val allegati: Int = 0,
    val imponibile: BigDecimal = BigDecimal.ZERO,
    val righe: List<RigaDocumentoCommerciale> = emptyList()
) {
    val totale: BigDecimal
        get() = righe.fold(BigDecimal.ZERO) { total, row -> total.add(row.imponibileRiga) }
            .add(righe.fold(BigDecimal.ZERO) { total, row -> total.add(row.iva) })
}

data class RigaDocumentoCommerciale(
    val id: Long = 0,
    val documentoId: Long = 0,
    val descrizione: String = "",
    val quantita: BigDecimal = BigDecimal.ONE,
    val prezzoUnitario: BigDecimal = BigDecimal.ZERO,
    val scontoPercentuale: BigDecimal = BigDecimal.ZERO,
    val aliquotaIva: BigDecimal = BigDecimal("22"),
    val naturaIva: String = ""
) {
    val imponibileRiga: BigDecimal
        get() = quantita.multiply(prezzoUnitario)
            .multiply(BigDecimal.ONE.subtract(scontoPercentuale.divide(BigDecimal("100"))))
            .setScale(2, java.math.RoundingMode.HALF_UP)
    val iva: BigDecimal
        get() = if (NaturaIva.esente(naturaIva)) BigDecimal.ZERO.setScale(2) else
            imponibileRiga.multiply(aliquotaIva)
                .divide(BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP)
    }

data class DocumentoTrasporto(
    val id: Long = 0,
    val tipo: String = "VENDITA",
    val serie: String = "",
    val numero: Int = 0,
    val anno: Int = 0,
    val data: String = "",
    val controparteId: Long = 0,
    val controparte: String = "",
    val destinazioneMerce: String = "",
    val causale: String = "",
    val note: String = "",
    val fatturaId: Long? = null,
    val fatturaNumero: String = "",
    val notaCreditoId: Long? = null,
    val notaCreditoNumero: String = "",
    val allegati: Int = 0,
    val imponibile: BigDecimal = BigDecimal.ZERO,
    val righe: List<RigaDocumentoTrasporto> = emptyList(),
    val fattureFornitore: List<DocumentoFornitore> = emptyList()
)

data class RigaDocumentoTrasporto(
    val id: Long = 0,
    val documentoId: Long = 0,
    val descrizione: String = "",
    val quantita: BigDecimal = BigDecimal.ONE,
    val prezzoUnitario: BigDecimal = BigDecimal.ZERO,
    val scontoPercentuale: BigDecimal = BigDecimal.ZERO,
    val aliquotaIva: BigDecimal = BigDecimal("22"),
    val naturaIva: String = ""
)

data class VersamentoIva(
    val id: Long = 0,
    val tipoPeriodo: String = "MENSILE",
    val anno: Int = 0,
    val periodo: Int = 0,
    val dataVersamento: String = "",
    val importo: BigDecimal = BigDecimal.ZERO,
    val riferimento: String = "",
    val note: String = ""
)

data class RiepilogoIva(
    val periodo: Int = 0,
    val etichetta: String = "",
    val ivaVendite: BigDecimal = BigDecimal.ZERO,
    val ivaAcquisti: BigDecimal = BigDecimal.ZERO,
    val versamentiRegistrati: BigDecimal = BigDecimal.ZERO
) {
    val differenzaInformativa: BigDecimal
        get() = ivaVendite.subtract(ivaAcquisti).subtract(versamentiRegistrati)
}

data class DashboardSummary(
    val fatturatoMese: BigDecimal = BigDecimal.ZERO,
    val incassatoMese: BigDecimal = BigDecimal.ZERO,
    val daIncassare: BigDecimal = BigDecimal.ZERO,
    val ivaIncassata: BigDecimal = BigDecimal.ZERO,
    val ordiniInAttesa: Int = 0,
    val preventiviInScadenza: Int = 0,
    val ddtDaFatturare: Int = 0
)

// --- Dashboard ---
data class DashboardStats(
    val fattureAnno: Int = 0,
    val fatturato: BigDecimal = BigDecimal.ZERO,
    val incassato: BigDecimal = BigDecimal.ZERO,
    val fattureAperte: Int = 0,
    val daPagareFornitori: BigDecimal = BigDecimal.ZERO,
    val clienti: Int = 0
)

data class MonthlyStats(
    val mese: Int = 0,
    val fatturato: BigDecimal = BigDecimal.ZERO,
    val incassato: BigDecimal = BigDecimal.ZERO
)

data class InvoicePage(
    val items: List<Fattura> = emptyList(),
    val page: Int = 1,
    val limit: Int = 20,
    val total: Long = 0,
    val totalPages: Long = 0
)

data class DashboardAnnual(
    val year: Int = 0,
    val fattureAnno: Int = 0,
    val fatturato: BigDecimal = BigDecimal.ZERO,
    val incassato: BigDecimal = BigDecimal.ZERO,
    val fattureAperte: Int = 0,
    val clienti: Int = 0,
    val monthlyStats: List<MonthlyStats> = emptyList()
)

data class CustomerInsight(
    val clienteId: Long = 0,
    val cliente: String = "",
    val fatture: Int = 0,
    val fatturato: BigDecimal = BigDecimal.ZERO,
    val incassato: BigDecimal = BigDecimal.ZERO,
    val giorniMediPagamento: BigDecimal? = null,
    val giorniMediRitardo: BigDecimal? = null,
    val percentualeAssolvimento: BigDecimal = BigDecimal.ZERO,
    val ruoli: List<String> = emptyList()
)

data class CustomerInsightPage(
    val items: List<CustomerInsight> = emptyList(),
    val page: Int = 1,
    val limit: Int = 20,
    val total: Long = 0,
    val totalPages: Long = 0,
    val datiPagamentoMancanti: Boolean = false
)

data class UpdatePaymentRequest(val paid: Boolean)

data class AziendaSettings(
    val ragioneSociale: String = "",
    val piva: String = "",
    val indirizzo: String = "",
    val cap: String = "",
    val citta: String = "",
    val provincia: String = "",
    val email: String = "",
    val telefono: String = "",
    val iban: String = "",
    val ivaDefault: BigDecimal = BigDecimal("22"),
    val pagamentoDefault: String = "",
    val logoPath: String = "",
    val firmaPath: String = "",
    val documentFont: String = "Arial",
    val documentPrimaryColor: String = "#1E3A8A",
    val documentAccentColor: String = "#2563EB",
    val documentPageMargin: Int = 15,
    val documentLayoutJson: String = "",
    val smtpHost: String = "",
    val smtpPort: Int = 587,
    val smtpSecurity: String = "STARTTLS",
    val smtpUsername: String = "",
    val smtpSender: String = "",
    val smtpConfigured: Boolean = false
)

data class DocumentLayoutElement(
    val id: String = "",
    val label: String = "",
    val x: Float = 0f,
    val y: Float = 0f,
    val w: Float = 0f,
    val h: Float = 0f
)

data class TestSmtpRequest(
    val host: String,
    val port: Int,
    val security: String,
    val username: String,
    val password: String,
    val sender: String
) {
    override fun toString(): String =
        "TestSmtpRequest(host=$host, port=$port, security=$security, username=$username, password=******, sender=$sender)"
}

data class SmtpSettingsRequest(
    val host: String,
    val port: Int,
    val security: String,
    val username: String,
    val password: String,
    val sender: String
) {
    override fun toString(): String =
        "SmtpSettingsRequest(host=$host, port=$port, security=$security, username=$username, password=******, sender=$sender)"
}

data class SmtpSettingsResponse(
    val smtpHost: String = "",
    val smtpPort: Int = 587,
    val smtpSecurity: String = "STARTTLS",
    val smtpUsername: String = "",
    val smtpSender: String = "",
    val smtpConfigured: Boolean = false
)
