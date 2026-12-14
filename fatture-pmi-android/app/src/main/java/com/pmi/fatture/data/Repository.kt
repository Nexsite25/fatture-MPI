package com.pmi.fatture.data

import androidx.room.withTransaction
import com.google.gson.Gson
import com.pmi.fatture.data.api.ApiClient
import com.pmi.fatture.data.api.ApiService
import com.pmi.fatture.data.api.AuthErrorMapper
import com.pmi.fatture.data.api.RemoteServerUrl
import com.pmi.fatture.data.local.AziendaSettingsEntity
import com.pmi.fatture.data.local.ClienteEntity
import com.pmi.fatture.data.local.DocumentoLocaleEntity
import com.pmi.fatture.data.local.FatturaEntity
import com.pmi.fatture.data.local.FornitoreEntity
import com.pmi.fatture.data.local.LocalDatabase
import com.pmi.fatture.data.local.ProdottoEntity
import com.pmi.fatture.data.local.SyncBaselineEntity
import com.pmi.fatture.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.asRequestBody
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.math.BigDecimal
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class Repository(
    private val session: SessionManager,
    private val localDatabase: LocalDatabase
) {

    private data class SyncValue(
        val type: String,
        val identity: String,
        val title: String,
        val payload: String,
        val signature: String
    ) {
        val key: String get() = "$type:$identity"
    }

    private val dao = localDatabase.dao()
    private val gson = Gson()
    private var api: ApiService? = null
    private val clientiRepository = ClientiRepository(
        dao = dao,
        isLocal = { isLocal() },
        api = { cachedApi() }
    )

    /** Crea il client Retrofit con token e base URL correnti. */
    fun api(token: String, baseUrl: String): ApiService {
        return ApiClient.build(RemoteServerUrl.normalize(baseUrl), token).also { api = it }
    }

    private fun cachedApi(): ApiService =
        api ?: throw IllegalStateException("Sessione cloud non inizializzata. Accedere di nuovo.")

    suspend fun login(baseUrl: String, token: String) {
        val normalizedUrl = RemoteServerUrl.normalize(baseUrl)
        val service = ApiClient.build(normalizedUrl, token)
        val health = service.health()
        check(health["status"] == "ok") { "Il server non ha restituito uno stato valido." }
        // health è pubblico: verifica Bearer prima di salvare la sessione.
        try {
            service.getCompanySettings()
        } catch (error: Exception) {
            throw IllegalStateException(AuthErrorMapper.loginFailureMessage(error), error)
        }
        session.saveSession(token, normalizedUrl)
        api(token, normalizedUrl)
    }

    suspend fun startLocalMode() {
        withContext(Dispatchers.IO) {
            localDatabase.openHelper.writableDatabase
        }
        session.startLocalMode()
        api = null
    }

    private suspend fun isLocal() = session.currentDataMode() == DataMode.LOCAL

    suspend fun isLocalMode(): Boolean = isLocal()

    suspend fun clienti(query: String = ""): List<Cliente> = clientiRepository.list(query.trim())

    suspend fun salvaCliente(c: Cliente): Cliente =
        if (isLocal()) {
            val id = dao.salvaCliente(c.toEntity())
            dao.cliente(id)?.toModel() ?: error("Il cliente salvato non è stato trovato.")
        } else if (c.id == 0L) {
            cachedApi().createCliente(c)
        } else {
            cachedApi().updateCliente(c.id, c)
        }

    suspend fun eliminaCliente(id: Long) {
        if (isLocal()) {
            if (dao.fattureCliente(id) > 0) {
                throw IllegalStateException("Impossibile eliminare un cliente collegato a una o più fatture.")
            }
            dao.eliminaCliente(id)
        } else {
            cachedApi().deleteCliente(id)
        }
    }

    suspend fun prodotti(): List<Prodotto> =
        if (isLocal()) dao.prodotti().map { it.toModel() } else cachedApi().getProdotti()

    suspend fun salvaProdotto(p: Prodotto): Prodotto =
        if (isLocal()) {
            val id = dao.salvaProdotto(p.toEntity())
            dao.prodotto(id)?.toModel() ?: error("Il prodotto salvato non è stato trovato.")
        } else if (p.id == 0L) {
            cachedApi().createProdotto(p)
        } else {
            cachedApi().updateProdotto(p.id, p)
        }

    suspend fun eliminaProdotto(id: Long) {
        if (isLocal()) dao.eliminaProdotto(id) else cachedApi().deleteProdotto(id)
    }

    suspend fun fornitori(): List<Fornitore> =
        if (isLocal()) dao.fornitori().map { it.toModel() } else cachedApi().getFornitori()

    suspend fun salvaFornitore(fornitore: Fornitore): Fornitore {
        if (!isLocal()) {
            return if (fornitore.id == 0L) cachedApi().createFornitore(fornitore)
            else cachedApi().updateFornitore(fornitore.id, fornitore)
        }
        val id = dao.salvaFornitore(fornitore.toEntity())
        return dao.fornitore(id)?.toModel() ?: error("Il fornitore salvato non è stato trovato.")
    }

    suspend fun eliminaFornitore(id: Long) {
        if (isLocal()) {
            val invoiceExists = localDocuments(
                "fatture-fornitore",
                DocumentoFornitore::class.java
            ).any { it.fornitoreId == id }
            check(!invoiceExists) {
                "Impossibile eliminare un fornitore collegato a una fattura."
            }
            dao.eliminaFornitore(id)
        } else {
            cachedApi().deleteFornitore(id)
        }
    }

    suspend fun fatture(
        query: String = "",
        dataDa: String? = null,
        dataA: String? = null,
        oraDa: String? = null,
        oraA: String? = null,
        stato: String? = null,
        ordine: String? = null
    ): List<Fattura> {
        val invoices = if (isLocal()) {
            dao.fatture().map { it.toModel() }
        } else {
            // Filtri data/stato lato server; query/ora/ordine restano client-side.
            cachedApi().getFatture(
                from = dataDa,
                to = dataA,
                status = stato?.takeIf { it.isNotBlank() }
            )
        }
        return InvoiceFilter.filter(invoices, query, dataDa, dataA, oraDa, oraA, stato, ordine)
    }

    suspend fun pdfFatturaPa(id: Long): ResponseBody {
        requireRemote("Esportazione FatturaPA")
        return cachedApi().downloadFatturaPa(id)
    }

    suspend fun fattura(id: Long): Fattura =
        if (isLocal()) dao.fattura(id)?.toModel() ?: throw NoSuchElementException("Fattura non trovata.")
        else cachedApi().getFattura(id)

    suspend fun creaFattura(request: FatturaRequest): Fattura {
        if (!isLocal()) {
            val data = runCatching { LocalDate.parse(request.data) }.getOrElse {
                throw IllegalArgumentException("Data fattura non valida.", it)
            }
            require(request.clienteId > 0) { "Selezionare un cliente." }
            require(request.righe.isNotEmpty()) { "Aggiungere almeno una riga alla fattura." }
            require(request.righe.all {
                it.descrizione.isNotBlank() && it.quantita.signum() > 0 &&
                    it.prezzoUnitario.signum() >= 0 && it.scontoPercentuale.signum() >= 0 &&
                    it.scontoPercentuale <= BigDecimal("100") && it.aliquotaIva.signum() >= 0
            }) { "Una o più righe fattura contengono valori non validi." }
            return cachedApi().createFattura(request.toCloudInvoice(data.year))
        }

        val data = try {
            LocalDate.parse(request.data)
        } catch (e: Exception) {
            throw IllegalArgumentException("Data fattura non valida.", e)
        }
        require(request.righe.isNotEmpty()) { "Aggiungere almeno una riga alla fattura." }
        require(request.pagamento.length <= 100) { "La modalità di pagamento supera 100 caratteri." }
        require(request.note.length <= 500) { "Le note superano 500 caratteri." }
        require(request.righe.all {
            it.descrizione.isNotBlank() && it.descrizione.length <= 300 &&
                it.quantita.signum() > 0 && it.prezzoUnitario.signum() >= 0 &&
                it.scontoPercentuale.signum() >= 0 && it.scontoPercentuale <= BigDecimal("100") &&
                it.aliquotaIva.signum() >= 0
        }) { "Una o più righe fattura contengono valori non validi." }

        return localDatabase.withTransaction {
            val cliente = dao.cliente(request.clienteId)
                ?: throw NoSuchElementException("Il cliente selezionato non esiste nell'archivio locale.")
            val righe = request.righe.map {
                RigaFattura(
                    descrizione = it.descrizione.trim(),
                    quantita = it.quantita,
                    prezzoUnitario = it.prezzoUnitario,
                    scontoPercentuale = it.scontoPercentuale,
                    aliquotaIva = it.aliquotaIva,
                    naturaIva = it.naturaIva
                )
            }
            val imponibile = righe.fold(BigDecimal.ZERO) { total, row -> total.add(row.imponibile) }
            val iva = righe.fold(BigDecimal.ZERO) { total, row -> total.add(row.iva) }
            val now = LocalDateTime.now().toString()
            val entity = FatturaEntity(
                numero = (dao.ultimoNumeroFattura(data.year) ?: 0) + 1,
                anno = data.year,
                data = data.toString(),
                emessaIl = now,
                pagataIl = null,
                clienteId = cliente.id,
                clienteDenominazione = cliente.ragioneSociale,
                stato = "EMESSA",
                pagamento = request.pagamento.trim(),
                note = request.note.trim(),
                imponibile = imponibile.toPlainString(),
                iva = iva.toPlainString(),
                totale = imponibile.add(iva).toPlainString(),
                righeJson = gson.toJson(righe)
            )
            val id = dao.creaFattura(entity)
            dao.fattura(id)?.toModel() ?: error("La fattura creata non è stata trovata.")
        }
    }

    suspend fun eliminaFattura(id: Long) {
        if (isLocal()) dao.eliminaFattura(id) else cachedApi().deleteFattura(id)
    }

    suspend fun aggiornaStatoFattura(id: Long, stato: String): Fattura {
        require(stato == "EMESSA" || stato == "PAGATA") { "Stato fattura non valido." }
        if (!isLocal()) {
            return cachedApi().updateFatturaStato(id, UpdatePaymentRequest(stato == "PAGATA"))
        }
        if (dao.fattura(id) == null) throw NoSuchElementException("Fattura non trovata.")
        dao.aggiornaStatoFattura(
            id = id,
            stato = stato,
            pagataIl = if (stato == "PAGATA") LocalDateTime.now().toString() else null
        )
        return fattura(id)
    }

    suspend fun previewFattura(draft: Fattura): InvoicePreviewResponse {
        if (!isLocal()) {
            return cachedApi().previewFattura(draft)
        }
        val cliente = if (draft.clienteId > 0) {
            dao.cliente(draft.clienteId)?.toModel()
        } else null
        val azienda = impostazioniAzienda()
        val errors = FatturaPaValidation.validate(draft, cliente, azienda)
        val html = InvoicePreviewHtml.of(draft, azienda)
        return InvoicePreviewResponse(html = html, errors = errors)
    }

    suspend fun pdfFattura(id: Long): ResponseBody {
        requireRemote("Esportazione PDF")
        return cachedApi().downloadInvoicePdf(id)
    }

    suspend fun inviaFatturaEmail(id: Long) {
        requireRemote("Invio email")
        cachedApi().sendInvoiceEmail(id)
    }

    suspend fun acquisti(tipo: String?): List<DocumentoFornitore> =
        (if (isLocal()) localDocuments("fatture-fornitore", DocumentoFornitore::class.java)
        else cachedApi().getAcquisti(null))
            .filter { tipo != "ORDINE" }

    suspend fun salvaAcquisto(invoice: DocumentoFornitore): DocumentoFornitore {
        require(invoice.fornitoreId > 0) { "Selezionare un fornitore." }
        require(invoice.numero.isNotBlank() && invoice.numero.length <= 100) {
            "Il numero della fattura fornitore è obbligatorio e non può superare 100 caratteri."
        }
        require(runCatching { LocalDate.parse(invoice.data) }.isSuccess) {
            "La data della fattura fornitore non è valida."
        }
        require(invoice.righe.isNotEmpty()) { "Aggiungere almeno una riga alla fattura fornitore." }
        require(invoice.righe.all {
            it.descrizione.isNotBlank() && it.descrizione.length <= 300 &&
                it.quantita.signum() > 0 && it.prezzoUnitario.signum() >= 0 &&
                it.scontoPercentuale.signum() >= 0 &&
                it.scontoPercentuale <= BigDecimal("100") && it.aliquotaIva.signum() >= 0
        }) { "Una o più righe della fattura fornitore non sono valide." }
        val total = invoice.righe.fold(BigDecimal.ZERO) { acc, row ->
            acc.add(row.imponibileRiga).add(row.iva)
        }
        val localMode = isLocal()
        val normalized = invoice.copy(
            fornitoreNome = if (localMode) {
                dao.fornitore(invoice.fornitoreId)?.ragioneSociale ?: invoice.fornitoreNome
            } else invoice.fornitoreNome,
            totale = total
        )
        if (localMode) {
            return saveLocalDocument("fatture-fornitore", normalized) { id ->
                normalized.copy(id = id)
            }
        }
        val request = FatturaFornitoreRequest(
            fornitoreId = normalized.fornitoreId,
            numero = normalized.numero.trim(),
            data = normalized.data,
            totale = normalized.totale,
            note = normalized.note.trim(),
            metodoPagamento = normalized.metodoPagamento.trim(),
            dataScadenza = normalized.scadenza,
            righe = normalized.righe
        )
        return if (normalized.id == 0L) cachedApi().createAcquisto(request)
        else cachedApi().updateAcquisto(normalized.id, request)
    }

    suspend fun eliminaAcquisto(id: Long) {
        if (isLocal()) dao.eliminaDocumento("fatture-fornitore", id)
        else cachedApi().deleteAcquisto(id)
    }

    suspend fun aggiornaPagamentoAcquisto(id: Long, paid: Boolean): DocumentoFornitore {
        if (isLocal()) {
            val current = localDocument("fatture-fornitore", id, DocumentoFornitore::class.java)
                ?: throw NoSuchElementException("Fattura fornitore non trovata.")
            val updated = current.copy(
                pagataIl = if (paid) LocalDate.now().toString() else null
            )
            return saveLocalDocument("fatture-fornitore", updated) { nextId ->
                updated.copy(id = nextId)
            }
        }
        return cachedApi().updateAcquistoPagamento(id, UpdatePaymentRequest(paid))
    }

    suspend fun documentiCommerciali(): List<DocumentoCommerciale> =
        if (isLocal()) localDocuments("documenti-commerciali", DocumentoCommerciale::class.java)
        else cachedApi().getDocumentiCommerciali()

    suspend fun salvaDocumentoCommerciale(document: DocumentoCommerciale): DocumentoCommerciale =
        if (isLocal()) saveLocalDocument("documenti-commerciali", document) { id ->
            document.copy(id = id)
        }
        else if (document.id == 0L) cachedApi().createDocumentoCommerciale(document)
        else cachedApi().updateDocumentoCommerciale(document.id, document)

    suspend fun eliminaDocumentoCommerciale(id: Long) {
        if (isLocal()) dao.eliminaDocumento("documenti-commerciali", id)
        else cachedApi().deleteDocumentoCommerciale(id)
    }

    suspend fun convertiDocumentoCommerciale(
        id: Long,
        target: String,
        details: Map<String, String> = emptyMap()
    ): Long {
        require(target in setOf("delivery-note", "sales-invoice", "purchase-invoice")) {
            "Tipo di conversione non valido."
        }
        requireRemote("Conversione documento")
        return cachedApi().convertiDocumentoCommerciale(id, target, details)["id"]
            ?: error("Il server non ha restituito l'identificativo del documento creato.")
    }

    suspend fun ddt(): List<DocumentoTrasporto> =
        if (isLocal()) localDocuments("ddt", DocumentoTrasporto::class.java) else cachedApi().getDdt()

    suspend fun salvaDdt(document: DocumentoTrasporto): DocumentoTrasporto =
        if (isLocal()) saveLocalDocument("ddt", document) { id -> document.copy(id = id) }
        else if (document.id == 0L) cachedApi().createDdt(document)
        else cachedApi().updateDdt(document.id, document)

    suspend fun eliminaDdt(id: Long) {
        if (isLocal()) dao.eliminaDocumento("ddt", id) else cachedApi().deleteDdt(id)
    }

    suspend fun versamentiIva(anno: Int): List<VersamentoIva> =
        if (isLocal()) localDocuments("versamenti-iva", VersamentoIva::class.java)
            .filter { it.anno == anno }
        else cachedApi().getVersamentiIva(anno)

    suspend fun salvaVersamentoIva(versamento: VersamentoIva): VersamentoIva =
        if (isLocal()) saveLocalDocument("versamenti-iva", versamento) { id ->
            versamento.copy(id = id)
        }
        else if (versamento.id == 0L) cachedApi().createVersamentoIva(versamento)
        else cachedApi().updateVersamentoIva(versamento.id, versamento)

    suspend fun eliminaVersamentoIva(id: Long) {
        if (isLocal()) dao.eliminaDocumento("versamenti-iva", id)
        else cachedApi().deleteVersamentoIva(id)
    }

    suspend fun riepilogoIva(anno: Int, periodo: String): List<RiepilogoIva> {
        require(periodo == "MENSILE" || periodo == "TRIMESTRALE") {
            "Il periodo IVA deve essere mensile o trimestrale."
        }
        if (!isLocal()) return cachedApi().getRiepilogoIva(anno, periodo)

        val periodCount = if (periodo == "MENSILE") 12 else 4
        val salesVat = dao.fatture().map { it.toModel() }
            .filter { it.anno == anno }
            .groupBy { invoice ->
                LocalDate.parse(invoice.data).let { date ->
                    if (periodo == "MENSILE") date.monthValue else (date.monthValue - 1) / 3 + 1
                }
            }
            .mapValues { (_, invoices) ->
                invoices.fold(BigDecimal.ZERO) { total, invoice -> total.add(invoice.iva) }
            }
        val purchaseInvoices = localDocuments("fatture-fornitore", DocumentoFornitore::class.java)
        val purchasesVat = purchaseInvoices.mapNotNull { invoice ->
            runCatching {
                val date = LocalDate.parse(invoice.data)
                if (date.year != anno) null else {
                    val period = if (periodo == "MENSILE") date.monthValue
                    else (date.monthValue - 1) / 3 + 1
                    period to invoice.iva
                }
            }.getOrNull()
        }.groupBy({ it.first }, { it.second })
            .mapValues { (_, amounts) -> amounts.fold(BigDecimal.ZERO, BigDecimal::add) }
        val payments = localDocuments("versamenti-iva", VersamentoIva::class.java)
            .filter { it.anno == anno && it.tipoPeriodo == periodo }
            .groupBy { it.periodo }
            .mapValues { (_, records) ->
                records.fold(BigDecimal.ZERO) { total, payment -> total.add(payment.importo) }
            }
        return (1..periodCount).map { index ->
            val label = if (periodo == "MENSILE") "%02d/%d".format(index, anno)
            else "T%d/%d".format(index, anno)
            RiepilogoIva(
                periodo = index,
                etichetta = label,
                ivaVendite = salesVat[index] ?: BigDecimal.ZERO,
                ivaAcquisti = purchasesVat[index] ?: BigDecimal.ZERO,
                versamentiRegistrati = payments[index] ?: BigDecimal.ZERO
            )
        }
    }

    suspend fun dashboardSummary(): DashboardSummary {
        requireRemote("Dashboard desktop")
        return cachedApi().getDashboard()
    }

    suspend fun giacenze(): List<Giacenza> {
        requireRemote("Magazzino")
        return cachedApi().getInventory()
    }

    suspend fun ricostruisciMagazzino(): Int {
        requireRemote("Ricostruzione magazzino")
        return cachedApi().rebuildInventory().created
    }

    suspend fun exportDatabaseBackup(destination: File) {
        requireRemote("Backup del database")
        withContext(Dispatchers.IO) {
            destination.parentFile?.mkdirs()
            cachedApi().downloadDatabaseBackup().use { response ->
                response.byteStream().use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
    }

    suspend fun restoreDatabaseBackup(source: File): Map<String, String> {
        requireRemote("Ripristino del database")
        return cachedApi().restoreDatabaseBackup(
            source.asRequestBody("application/sql".toMediaType())
        )
    }

    suspend fun stats(anno: Int): DashboardStats {
        val local = isLocal()
        val invoices = if (local) dao.fatture().map { it.toModel() } else cachedApi().getFatture()
        val purchases = acquisti(null)
        val clientiCount = if (local) dao.clienti().size else cachedApi().getClienti().size
        return DashboardStatsCalculator.fromInvoicesAndPurchases(
            anno = anno,
            invoices = invoices,
            purchases = purchases,
            clientiCount = clientiCount
        )
    }

    suspend fun statisticheMensili(anno: Int): List<MonthlyStats> {
        val source = if (isLocal()) dao.fatture().map { it.toModel() } else cachedApi().getFatture()
        val invoices = source.filter { it.anno == anno }
        return (1..12).map { month ->
            val monthly = invoices.filter { invoice ->
                runCatching { LocalDate.parse(invoice.data).monthValue == month }.getOrDefault(false)
            }
            MonthlyStats(
                mese = month,
                fatturato = monthly.fold(BigDecimal.ZERO) { total, invoice -> total.add(invoice.totale) },
                incassato = monthly.filter { it.stato == "PAGATA" }
                    .fold(BigDecimal.ZERO) { total, invoice -> total.add(invoice.totale) }
            )
        }
    }

    suspend fun impostazioniAzienda(): AziendaSettings {
        if (!isLocal()) return cachedApi().getCompanySettings()
        val stored = dao.impostazioniAzienda() ?: return AziendaSettings()
        return gson.fromJson(stored.json, AziendaSettings::class.java)
            ?: error("Le impostazioni locali non sono leggibili.")
    }

    suspend fun salvaImpostazioniAzienda(settings: AziendaSettings): AziendaSettings {
        if (!isLocal()) {
            require(settings.ragioneSociale.isNotBlank()) { "La ragione sociale aziendale è obbligatoria." }
            return cachedApi().updateCompanySettings(settings.copy(
                smtpHost = "",
                smtpUsername = "",
                smtpSender = "",
                smtpConfigured = false
            ))
        }
        require(settings.smtpHost.isBlank() && settings.smtpSender.isBlank()) {
            "La configurazione SMTP è disponibile solo con una connessione cloud."
        }
        dao.salvaImpostazioniAzienda(
            AziendaSettingsEntity(json = gson.toJson(settings.copy(
                smtpHost = "",
                smtpUsername = "",
                smtpSender = "",
                smtpConfigured = false
            )))
        )
        return settings.copy(
            smtpHost = "",
            smtpUsername = "",
            smtpSender = "",
            smtpConfigured = false
        )
    }

    suspend fun testaSmtp(request: TestSmtpRequest) {
        requireRemote("Test SMTP")
        validateSmtpEndpoint(request.host, request.port)
        require(request.security == "STARTTLS" || request.security == "SSL_TLS") {
            "SMTP richiede STARTTLS o SSL/TLS."
        }
        cachedApi().testSmtpSettings(request)
    }

    suspend fun salvaSmtp(request: SmtpSettingsRequest) {
        requireRemote("Configurazione SMTP")
        validateSmtpEndpoint(request.host, request.port)
        require(request.security == "STARTTLS" || request.security == "SSL_TLS") {
            "SMTP richiede STARTTLS o SSL/TLS."
        }
        require(request.username.isBlank() || request.password.isNotBlank()) {
            "La password SMTP è obbligatoria quando è configurato un utente."
        }
        cachedApi().updateSmtpSettings(request)
    }

    private fun validateSmtpEndpoint(host: String, port: Int) {
        require(host.isNotBlank()) { "Il server SMTP è obbligatorio." }
        require(port in 1..65535) { "La porta SMTP deve essere compresa tra 1 e 65535." }
    }

    suspend fun previewManualSync(): List<SyncItem> {
        val remote = syncApi()
        val localValues = localSyncValues()
        val remoteValues = remoteSyncValues(remote)
        val localByKey = uniqueSyncValues(localValues)
        val remoteByKey = uniqueSyncValues(remoteValues)
        val baselineByKey = dao.syncBaselines().associateBy { it.key }

        return (localByKey.keys + remoteByKey.keys + baselineByKey.keys).toSortedSet().mapNotNull { key ->
            val local = localByKey[key]
            val cloud = remoteByKey[key]
            val baseline = baselineByKey[key]
            if (local == null && cloud == null) {
                dao.eliminaSyncBaseline(key)
                return@mapNotNull null
            }
            val action = ManualSyncPolicy.action(
                localSignature = local?.signature,
                cloudSignature = cloud?.signature,
                baselineLocalSignature = baseline?.localJson?.let(::signature),
                baselineCloudSignature = baseline?.cloudJson?.let(::signature)
            )
            if (action == SyncAction.NO_OP && local != null && cloud != null) {
                dao.salvaSyncBaseline(SyncBaselineEntity(key, local.payload, cloud.payload))
                return@mapNotNull null
            }
            if (action == SyncAction.NO_OP) return@mapNotNull null
            SyncItem(
                key = key,
                type = local?.type ?: cloud!!.type,
                title = local?.title ?: cloud!!.title,
                localSummary = local?.let { summary(it) } ?: "Record eliminato nell'archivio locale",
                cloudSummary = cloud?.let { summary(it) } ?: "Record eliminato nell'archivio cloud",
                localPayload = local?.payload,
                cloudPayload = cloud?.payload,
                conflict = action == SyncAction.CONFLICT
            )
        }
    }

    suspend fun applyManualSync(
        plannedItems: List<SyncItem>,
        resolutions: Map<String, SyncSide>
    ): List<String> {
        val unresolved = plannedItems.filter { it.conflict && it.key !in resolutions }
        require(unresolved.isEmpty()) {
            "Scegliere quale archivio mantenere per ogni conflitto prima di sincronizzare."
        }
        val currentItems = previewManualSync().associateBy { it.key }
        check(plannedItems.all { planned ->
            val current = currentItems[planned.key]
            current != null && current.localPayload == planned.localPayload &&
                current.cloudPayload == planned.cloudPayload
        }) {
            "I dati sono cambiati dopo l'anteprima. Aggiornare l'anteprima e rivedere i conflitti."
        }

        val localInvoiceNumbers = plannedItems
            .filter { it.type == "fattura" && it.localPayload != null }
            .mapNotNull { item ->
                gson.fromJson(item.localPayload, Fattura::class.java)
                    .takeIf { item.cloudPayload == null && resolutions[item.key] != SyncSide.CLOUD }
                    ?.let { it.id to (it.anno to it.numero) }
            }
            .toMap()
        val ordered = plannedItems.sortedBy { item ->
            val source = resolutions[item.key] ?: if (item.localPayload != null) SyncSide.LOCAL else SyncSide.CLOUD
            val sourcePayload = if (source == SyncSide.LOCAL) item.localPayload else item.cloudPayload
            if (sourcePayload == null) -syncPriority(item.type) else syncPriority(item.type)
        }
        for (item in ordered) {
            val source = when {
                item.conflict -> resolutions.getValue(item.key)
                item.localPayload != null -> SyncSide.LOCAL
                else -> SyncSide.CLOUD
            }
            if (source == SyncSide.LOCAL) {
                val payload = item.localPayload
                if (payload == null) deleteFromCloud(item.type, item.cloudPayload!!)
                else syncToCloud(item.type, payload, item.cloudPayload)
            } else {
                val payload = item.cloudPayload
                if (payload == null) deleteFromLocal(item.type, item.localPayload!!)
                else syncToLocal(item.type, payload, item.localPayload)
            }
        }
        refreshSyncBaselines()
        return localInvoiceNumbers.mapNotNull { (id, original) ->
            dao.fattura(id)?.toModel()?.let { current ->
                if (current.anno != original.first || current.numero != original.second) {
                    "La fattura locale è stata rinumerata dal server come ${current.numeroFormattato}."
                } else null
            }
        }
    }

    private suspend fun refreshSyncBaselines() {
        val localByKey = uniqueSyncValues(localSyncValues())
        // Baseline refresh always uses a full cloud pull, then advances the sync cursor.
        val remoteByKey = uniqueSyncValues(fetchRemoteSyncValues(syncApi(), since = null))
        val currentKeys = (localByKey.keys intersect remoteByKey.keys)
        val existing = dao.syncBaselines().map { it.key }.toSet()
        (existing - currentKeys).forEach { dao.eliminaSyncBaseline(it) }
        currentKeys.forEach { key ->
            dao.salvaSyncBaseline(
                SyncBaselineEntity(key, localByKey.getValue(key).payload, remoteByKey.getValue(key).payload)
            )
        }
        session.saveLastFullSyncAt(java.time.Instant.now().toString())
    }

    private suspend fun syncApi(): ApiService {
        if (session.currentDataMode() == DataMode.REMOTE) return cachedApi()
        val tokenValue = session.token.first()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Per sincronizzare serve prima collegarsi al cloud.")
        val urlValue = session.baseUrl.first()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Indirizzo cloud non configurato. Collegarsi al cloud prima di usare l'archivio locale.")
        return api(tokenValue, RemoteServerUrl.normalize(urlValue))
    }

    private suspend fun localSyncValues(): List<SyncValue> {
        val clients = dao.clienti().map { it.toModel() }
        val products = dao.prodotti().map { it.toModel() }
        val suppliers = dao.fornitori().map { it.toModel() }
        val invoices = dao.fatture().map { it.toModel() }
        val purchases = localDocuments("fatture-fornitore", DocumentoFornitore::class.java)
        val commercial = localDocuments("documenti-commerciali", DocumentoCommerciale::class.java)
        val delivery = localDocuments("ddt", DocumentoTrasporto::class.java)
        val payments = localDocuments("versamenti-iva", VersamentoIva::class.java)
        val settings = dao.impostazioniAzienda()?.let {
            gson.fromJson(it.json, AziendaSettings::class.java)
        } ?: AziendaSettings()
        return buildSyncValues(clients, products, suppliers, invoices, purchases, commercial, delivery, payments, settings)
    }

    /**
     * Cloud view for sync comparison. Incremental pulls are merged onto the last
     * known cloud baselines so keys absent from the delta are not treated as deletes.
     * Does not advance [SessionManager.lastFullSyncAt] (preview-safe).
     */
    private suspend fun remoteSyncValues(remote: ApiService): List<SyncValue> {
        val since = session.lastFullSyncAt.first()?.takeIf { it.isNotBlank() }
        val baselines = dao.syncBaselines()
        if (since == null || baselines.isEmpty()) {
            return fetchRemoteSyncValues(remote, since = null)
        }
        return mergeIncrementalCloud(baselines, fetchRemoteSyncValues(remote, since))
    }

    private suspend fun fetchRemoteSyncValues(remote: ApiService, since: String?): List<SyncValue> {
        val clients = remote.getClienti(since)
        val products = remote.getProdotti(since)
        // Fornitori sempre completi: le chiavi acquisto dipendono dall'identità fornitore.
        val suppliers = remote.getFornitori(null)
        val invoices = remote.getFatture(updatedSince = since)
        val purchases = remote.getAcquisti(null, since)
        val commercial = remote.getDocumentiCommerciali(since)
        val delivery = remote.getDdt(since)
        val payments = remote.getAllVersamentiIva()
        val settings = remote.getCompanySettings()
        return buildSyncValues(
            clients, products, suppliers, invoices, purchases, commercial, delivery, payments, settings
        )
    }

    private fun mergeIncrementalCloud(
        baselines: List<SyncBaselineEntity>,
        delta: List<SyncValue>
    ): List<SyncValue> {
        val merged = linkedMapOf<String, SyncValue>()
        for (baseline in baselines) {
            val cloudJson = baseline.cloudJson ?: continue
            val type = baseline.key.substringBefore(':')
            val identity = baseline.key.substringAfter(':', missingDelimiterValue = "")
            if (identity.isEmpty()) continue
            merged[baseline.key] = SyncValue(
                type = type,
                identity = identity,
                title = titleFromCloudPayload(type, cloudJson),
                payload = cloudJson,
                signature = signature(cloudJson)
            )
        }
        for (value in delta) {
            merged[value.key] = value
        }
        return merged.values.toList()
    }

    private fun titleFromCloudPayload(type: String, payload: String): String {
        return try {
            when (type) {
                "cliente" -> gson.fromJson(payload, Cliente::class.java).ragioneSociale
                "fornitore" -> gson.fromJson(payload, Fornitore::class.java).ragioneSociale
                "prodotto" -> gson.fromJson(payload, Prodotto::class.java).descrizione
                "fattura" -> gson.fromJson(payload, Fattura::class.java).let {
                    "Fattura ${it.numeroFormattato} · ${it.clienteDenominazione}"
                }
                "acquisto" -> gson.fromJson(payload, DocumentoFornitore::class.java).let {
                    "Acquisto ${it.numero} · ${it.fornitoreNome}"
                }
                "commerciale" -> gson.fromJson(payload, DocumentoCommerciale::class.java).let {
                    "${it.categoria} ${it.serie}${it.numero}/${it.anno} · ${it.controparte}"
                }
                "ddt" -> gson.fromJson(payload, DocumentoTrasporto::class.java).let {
                    "DDT ${it.serie}${it.numero}/${it.anno} · ${it.controparte}"
                }
                "iva" -> gson.fromJson(payload, VersamentoIva::class.java).let {
                    "Versamento IVA ${it.tipoPeriodo} ${it.periodo}/${it.anno}"
                }
                "azienda" -> "Impostazioni aziendali"
                else -> type
            }
        } catch (_: Exception) {
            type
        }
    }

    private fun buildSyncValues(
        clients: List<Cliente>,
        products: List<Prodotto>,
        suppliers: List<Fornitore>,
        invoices: List<Fattura>,
        purchases: List<DocumentoFornitore>,
        commercial: List<DocumentoCommerciale>,
        delivery: List<DocumentoTrasporto>,
        payments: List<VersamentoIva>,
        settings: AziendaSettings
    ): List<SyncValue> {
        val supplierKeys = suppliers.associate { it.id to identityFornitore(it) }
        val entries = mutableListOf<SyncValue>()
        fun <T : Any> add(
            type: String,
            values: List<T>,
            identity: (T) -> String,
            title: (T) -> String
        ) {
            values.forEach { value ->
                val payload = gson.toJson(value)
                entries += SyncValue(type, identity(value), title(value), payload, signature(payload))
            }
        }
        add("cliente", clients, ::identityCliente) { it.ragioneSociale }
        add("prodotto", products, ::identityProdotto) { it.descrizione }
        add("fornitore", suppliers, ::identityFornitore) { it.ragioneSociale }
        add("fattura", invoices, { "${it.anno}:${it.numero}" }) {
            "Fattura ${it.numeroFormattato} · ${it.clienteDenominazione}"
        }
        add("acquisto", purchases, {
            identityAcquisto(it, supplierKeys[it.fornitoreId])
        }) { "Acquisto ${it.numero} · ${it.fornitoreNome}" }
        add("commerciale", commercial, {
            "${it.categoria}:${it.tipo}:${it.serie}:${it.anno}:${it.numero}"
        }) { "${it.categoria} ${it.serie}${it.numero}/${it.anno} · ${it.controparte}" }
        add("ddt", delivery, { identityDdt(it) }) { "DDT ${it.serie}${it.numero}/${it.anno} · ${it.controparte}" }
        add("iva", payments, {
            "${it.tipoPeriodo}:${it.anno}:${it.periodo}"
        }) { "Versamento IVA ${it.tipoPeriodo} ${it.periodo}/${it.anno}" }
        val companyJson = gson.toJson(settings.copy(
            smtpHost = "", smtpUsername = "", smtpSender = "", smtpConfigured = false
        ))
        entries += SyncValue("azienda", "azienda", "Impostazioni aziendali", companyJson, signature(companyJson))
        return entries
    }

    private fun uniqueSyncValues(values: List<SyncValue>): Map<String, SyncValue> {
        val grouped = values.groupBy { it.key }
        val duplicate = grouped.entries.firstOrNull { it.value.size > 1 }
        check(duplicate == null) {
            "Chiave di sincronizzazione ambigua per ${duplicate?.key}. Correggere o distinguere i record prima di procedere."
        }
        return grouped.mapValues { it.value.single() }
    }

    private fun identityCliente(value: Cliente): String =
        when {
            value.piva.isNotBlank() -> "piva:${normalizeIdentity(value.piva)}"
            value.cf.isNotBlank() -> "cf:${normalizeIdentity(value.cf)}"
            else -> "nome:${normalizeIdentity(value.ragioneSociale)}:${normalizeIdentity(value.citta)}"
        }

    private fun identityFornitore(value: Fornitore): String =
        when {
            value.piva.isNotBlank() -> "piva:${normalizeIdentity(value.piva)}"
            value.cf.isNotBlank() -> "cf:${normalizeIdentity(value.cf)}"
            else -> "nome:${normalizeIdentity(value.ragioneSociale)}:${normalizeIdentity(value.citta)}"
        }

    private fun identityProdotto(value: Prodotto): String =
        if (value.codice.isNotBlank()) "codice:${normalizeIdentity(value.codice)}"
        else "descrizione:${normalizeIdentity(value.descrizione)}"

    private fun identityAcquisto(value: DocumentoFornitore, supplierIdentity: String?): String =
        "${supplierIdentity ?: normalizeIdentity(value.fornitoreNome)}:${value.numero.trim().lowercase()}:${value.data}"

    private fun normalizeIdentity(value: String): String =
        value.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun signature(payload: String): String {
        fun normalize(element: JsonElement): JsonElement {
            if (element.isJsonObject) {
                val result = JsonObject()
                element.asJsonObject.entrySet().sortedBy { it.key }.forEach { (key, value) ->
                    if (key != "id" && !key.endsWith("Id", ignoreCase = true)) {
                        result.add(key, normalize(value))
                    }
                }
                return result
            }
            if (element.isJsonArray) {
                val result = com.google.gson.JsonArray()
                element.asJsonArray.forEach { result.add(normalize(it)) }
                return result
            }
            return element.deepCopy()
        }
        return gson.toJson(normalize(JsonParser.parseString(payload)))
    }

    private fun syncPriority(type: String): Int = when (type) {
        "cliente", "fornitore", "prodotto", "azienda" -> 0
        "fattura", "acquisto" -> 1
        "ddt" -> 2
        else -> 3
    }

    private fun summary(value: SyncValue): String {
        val payload = JsonParser.parseString(value.payload).asJsonObject
        fun text(name: String) = payload.get(name)?.takeIf { !it.isJsonNull }?.asString.orEmpty()
        return when (value.type) {
            "cliente", "fornitore" -> listOf(text("ragioneSociale"), text("piva"), text("email"))
                .filter { it.isNotBlank() }.joinToString(" · ")
            "prodotto" -> listOf(text("codice"), text("descrizione"), text("prezzo"))
                .filter { it.isNotBlank() }.joinToString(" · ")
            "fattura" -> listOf(text("numeroFormattato"), text("clienteDenominazione"), text("totale"), text("stato"))
                .filter { it.isNotBlank() }.joinToString(" · ")
            "acquisto" -> listOf(text("numero"), text("fornitoreNome"), text("data"), text("totale"), text("stato"))
                .filter { it.isNotBlank() }.joinToString(" · ")
            "commerciale" -> listOf(text("categoria"), text("numero"), text("anno"), text("controparte"), text("stato"))
                .filter { it.isNotBlank() }.joinToString(" · ")
            "ddt" -> listOf(text("serie"), text("numero"), text("anno"), text("controparte"))
                .filter { it.isNotBlank() }.joinToString(" · ")
            "iva" -> listOf(text("tipoPeriodo"), text("periodo"), text("anno"), text("importo"))
                .filter { it.isNotBlank() }.joinToString(" · ")
            else -> "Impostazioni aziendali"
        }
    }

    private suspend fun syncToCloud(type: String, payload: String, currentCloudPayload: String?) {
        val remote = syncApi()
        val remoteId = currentCloudPayload?.let { gson.fromJson(it, SyncId::class.java).id }
        when (type) {
            "cliente" -> {
                val value = gson.fromJson(payload, Cliente::class.java)
                if (remoteId == null) remote.createCliente(value.copy(id = 0))
                else remote.updateCliente(remoteId, value.copy(id = remoteId))
            }
            "prodotto" -> {
                val value = gson.fromJson(payload, Prodotto::class.java)
                if (remoteId == null) remote.createProdotto(value.copy(id = 0))
                else remote.updateProdotto(remoteId, value.copy(id = remoteId))
            }
            "fornitore" -> {
                val value = gson.fromJson(payload, Fornitore::class.java)
                if (remoteId == null) remote.createFornitore(value.copy(id = 0))
                else remote.updateFornitore(remoteId, value.copy(id = remoteId))
            }
            "fattura" -> {
                val value = gson.fromJson(payload, Fattura::class.java)
                val mapped = value.copy(clienteId = resolveCloudClienteId(value.clienteId))
                if (remoteId == null) {
                    val created = remote.createFattura(mapped.copy(id = 0))
                    if (created.anno != value.anno || created.numero != value.numero) {
                        check(dao.fatture().none {
                            it.id != value.id && it.anno == created.anno && it.numero == created.numero
                        }) {
                            "Il server ha assegnato ${created.numeroFormattato}, già usata da un'altra fattura locale. Risolvere la numerazione e riprovare."
                        }
                        dao.salvaFattura(value.copy(
                            anno = created.anno,
                            numero = created.numero
                        ).toEntity())
                    }
                } else {
                    remote.updateFattura(remoteId, mapped.copy(id = remoteId))
                }
            }
            "acquisto" -> {
                val value = gson.fromJson(payload, DocumentoFornitore::class.java)
                val request = FatturaFornitoreRequest(
                    fornitoreId = resolveCloudFornitoreId(value.fornitoreId),
                    numero = value.numero,
                    data = value.data,
                    totale = value.totale,
                    note = value.note,
                    metodoPagamento = value.metodoPagamento,
                    dataScadenza = value.scadenza,
                    righe = value.righe
                )
                if (remoteId == null) remote.createAcquisto(request)
                else remote.updateAcquisto(remoteId, request)
            }
            "commerciale" -> {
                val value = gson.fromJson(payload, DocumentoCommerciale::class.java)
                val mapped = value.copy(
                    controparteId = if (value.tipo == "ACQUISTO")
                        resolveCloudFornitoreId(value.controparteId)
                    else resolveCloudClienteId(value.controparteId),
                    documentoConvertitoId = value.documentoConvertitoId?.let {
                        resolveCloudCommercialTargetId(value)
                    }
                )
                if (remoteId == null) remote.createDocumentoCommerciale(mapped.copy(id = 0))
                else remote.updateDocumentoCommerciale(remoteId, mapped.copy(id = remoteId))
            }
            "ddt" -> {
                val value = gson.fromJson(payload, DocumentoTrasporto::class.java)
                val mapped = value.copy(
                    controparteId = if (value.tipo == "ACQUISTO")
                        resolveCloudFornitoreId(value.controparteId)
                    else resolveCloudClienteId(value.controparteId),
                    fatturaId = value.fatturaId?.let { resolveCloudFatturaId(it) },
                    notaCreditoId = value.notaCreditoId?.let { resolveCloudFatturaId(it) },
                    fattureFornitore = value.fattureFornitore.map { invoice ->
                        mapPurchaseToCloud(invoice)
                    }
                )
                if (remoteId == null) remote.createDdt(mapped.copy(id = 0))
                else remote.updateDdt(remoteId, mapped.copy(id = remoteId))
            }
            "iva" -> {
                val value = gson.fromJson(payload, VersamentoIva::class.java)
                if (remoteId == null) remote.createVersamentoIva(value.copy(id = 0))
                else remote.updateVersamentoIva(remoteId, value.copy(id = remoteId))
            }
            "azienda" -> remote.updateCompanySettings(gson.fromJson(payload, AziendaSettings::class.java))
            else -> error("Tipo di record non sincronizzabile: $type")
        }
    }

    private suspend fun syncToLocal(type: String, payload: String, currentLocalPayload: String?) {
        val localId = currentLocalPayload?.let { gson.fromJson(it, SyncId::class.java).id } ?: 0L
        when (type) {
            "cliente" -> {
                val value = gson.fromJson(payload, Cliente::class.java)
                dao.salvaCliente(value.copy(id = localId).toEntity())
            }
            "prodotto" -> {
                val value = gson.fromJson(payload, Prodotto::class.java)
                dao.salvaProdotto(value.copy(id = localId).toEntity())
            }
            "fornitore" -> {
                val value = gson.fromJson(payload, Fornitore::class.java)
                dao.salvaFornitore(value.copy(id = localId).toEntity())
            }
            "fattura" -> {
                val value = gson.fromJson(payload, Fattura::class.java)
                val clienteId = resolveLocalClienteId(value.clienteId)
                dao.salvaFattura(value.copy(id = localId, clienteId = clienteId).toEntity())
            }
            "acquisto" -> {
                val value = gson.fromJson(payload, DocumentoFornitore::class.java)
                val mapped = value.copy(
                    id = localId,
                    fornitoreId = resolveLocalFornitoreId(value.fornitoreId)
                )
                saveLocalDocument("fatture-fornitore", mapped) { mapped.copy(id = it) }
            }
            "commerciale" -> {
                val value = gson.fromJson(payload, DocumentoCommerciale::class.java)
                val partyId = if (value.tipo == "ACQUISTO")
                    resolveLocalFornitoreId(value.controparteId)
                else resolveLocalClienteId(value.controparteId)
                val mapped = value.copy(
                    id = localId,
                    controparteId = partyId,
                    documentoConvertitoId = value.documentoConvertitoId?.let {
                        resolveLocalCommercialTargetId(value)
                    }
                )
                saveLocalDocument("documenti-commerciali", mapped) { mapped.copy(id = it) }
            }
            "ddt" -> {
                val value = gson.fromJson(payload, DocumentoTrasporto::class.java)
                val partyId = if (value.tipo == "ACQUISTO")
                    resolveLocalFornitoreId(value.controparteId)
                else resolveLocalClienteId(value.controparteId)
                val mapped = value.copy(
                    id = localId,
                    controparteId = partyId,
                    fatturaId = value.fatturaId?.let { resolveLocalFatturaId(it) },
                    notaCreditoId = value.notaCreditoId?.let { resolveLocalFatturaId(it) },
                    fattureFornitore = value.fattureFornitore.map { invoice ->
                        mapPurchaseToLocal(invoice)
                    }
                )
                saveLocalDocument("ddt", mapped) { mapped.copy(id = it) }
            }
            "iva" -> {
                val value = gson.fromJson(payload, VersamentoIva::class.java).copy(id = localId)
                saveLocalDocument("versamenti-iva", value) { value.copy(id = it) }
            }
            "azienda" -> {
                val settings = gson.fromJson(payload, AziendaSettings::class.java)
                require(settings.ragioneSociale.isNotBlank()) {
                    "La ragione sociale aziendale è obbligatoria per importare le impostazioni."
                }
                dao.salvaImpostazioniAzienda(AziendaSettingsEntity(
                    json = gson.toJson(settings.copy(
                        smtpHost = "",
                        smtpUsername = "",
                        smtpSender = "",
                        smtpConfigured = false
                    ))
                ))
            }
            else -> error("Tipo di record non sincronizzabile: $type")
        }
    }

    private suspend fun deleteFromCloud(type: String, payload: String) {
        val remote = syncApi()
        val id = gson.fromJson(payload, SyncId::class.java).id
        when (type) {
            "cliente" -> remote.deleteCliente(id)
            "prodotto" -> remote.deleteProdotto(id)
            "fornitore" -> remote.deleteFornitore(id)
            "fattura" -> remote.deleteFattura(id)
            "acquisto" -> remote.deleteAcquisto(id)
            "commerciale" -> remote.deleteDocumentoCommerciale(id)
            "ddt" -> remote.deleteDdt(id)
            "iva" -> remote.deleteVersamentoIva(id)
            else -> error("Non è possibile eliminare il tipo di record $type.")
        }
    }

    private suspend fun deleteFromLocal(type: String, payload: String) {
        val id = gson.fromJson(payload, SyncId::class.java).id
        when (type) {
            "cliente" -> {
                check(dao.fattureCliente(id) == 0) {
                    "Il cliente locale è collegato a fatture. Eliminare prima le fatture o scegliere il cloud."
                }
                dao.eliminaCliente(id)
            }
            "prodotto" -> dao.eliminaProdotto(id)
            "fornitore" -> {
                check(localDocuments("fatture-fornitore", DocumentoFornitore::class.java)
                    .none { it.fornitoreId == id }) {
                    "Il fornitore locale è collegato a fatture. Eliminare prima le fatture o scegliere il cloud."
                }
                dao.eliminaFornitore(id)
            }
            "fattura" -> dao.eliminaFattura(id)
            "acquisto" -> dao.eliminaDocumento("fatture-fornitore", id)
            "commerciale" -> dao.eliminaDocumento("documenti-commerciali", id)
            "ddt" -> dao.eliminaDocumento("ddt", id)
            "iva" -> dao.eliminaDocumento("versamenti-iva", id)
            else -> error("Non è possibile eliminare il tipo di record $type.")
        }
    }

    private data class SyncId(val id: Long = 0)

    private suspend fun resolveCloudClienteId(localId: Long): Long {
        val local = dao.cliente(localId)?.toModel()
            ?: throw IllegalStateException("Cliente locale $localId non trovato; sincronizzare prima i clienti.")
        return syncApi().getClienti().singleOrNull { identityCliente(it) == identityCliente(local) }?.id
            ?: throw IllegalStateException("Il cliente ${local.ragioneSociale} deve essere sincronizzato prima.")
    }

    private suspend fun resolveCloudFornitoreId(localId: Long): Long {
        val local = dao.fornitore(localId)?.toModel()
            ?: throw IllegalStateException("Fornitore locale $localId non trovato; sincronizzare prima i fornitori.")
        return syncApi().getFornitori().singleOrNull { identityFornitore(it) == identityFornitore(local) }?.id
            ?: throw IllegalStateException("Il fornitore ${local.ragioneSociale} deve essere sincronizzato prima.")
    }

    private suspend fun resolveLocalClienteId(remoteId: Long): Long {
        val remote = syncApi().getClienti().singleOrNull { it.id == remoteId }
            ?: throw IllegalStateException("Cliente cloud $remoteId non trovato; sincronizzare prima i clienti.")
        return dao.clienti().map { it.toModel() }
            .singleOrNull { identityCliente(it) == identityCliente(remote) }?.id
            ?: throw IllegalStateException("Il cliente ${remote.ragioneSociale} deve essere importato prima.")
    }

    private suspend fun resolveLocalFornitoreId(remoteId: Long): Long {
        val remote = syncApi().getFornitori().singleOrNull { it.id == remoteId }
            ?: throw IllegalStateException("Fornitore cloud $remoteId non trovato; sincronizzare prima i fornitori.")
        return dao.fornitori().map { it.toModel() }
            .singleOrNull { identityFornitore(it) == identityFornitore(remote) }?.id
            ?: throw IllegalStateException("Il fornitore ${remote.ragioneSociale} deve essere importato prima.")
    }

    private suspend fun resolveCloudFatturaId(localId: Long): Long {
        val local = dao.fattura(localId)?.toModel()
            ?: throw IllegalStateException("Fattura locale $localId non trovata.")
        return syncApi().getFatture().singleOrNull { it.anno == local.anno && it.numero == local.numero }?.id
            ?: throw IllegalStateException("La fattura ${local.numeroFormattato} deve essere sincronizzata prima.")
    }

    private suspend fun resolveLocalFatturaId(remoteId: Long): Long {
        val remote = syncApi().getFatture().singleOrNull { it.id == remoteId }
            ?: throw IllegalStateException("Fattura cloud $remoteId non trovata.")
        return dao.fatture().map { it.toModel() }
            .singleOrNull { it.anno == remote.anno && it.numero == remote.numero }?.id
            ?: throw IllegalStateException("La fattura ${remote.numeroFormattato} deve essere importata prima.")
    }

    private suspend fun resolveCloudAcquistoId(localId: Long): Long {
        val local = localDocuments("fatture-fornitore", DocumentoFornitore::class.java)
            .singleOrNull { it.id == localId }
            ?: throw IllegalStateException("Fattura fornitore locale $localId non trovata.")
        val localSupplier = dao.fornitore(local.fornitoreId)?.toModel()
            ?: throw IllegalStateException("Il fornitore della fattura locale non è disponibile.")
        val key = identityAcquisto(local, identityFornitore(localSupplier))
        val remote = syncApi()
        val suppliers = remote.getFornitori().associate { it.id to identityFornitore(it) }
        return remote.getAcquisti(null).singleOrNull {
            identityAcquisto(it, suppliers[it.fornitoreId]) == key
        }?.id ?: throw IllegalStateException("La fattura fornitore ${local.numero} deve essere sincronizzata prima.")
    }

    private suspend fun resolveLocalAcquistoId(remoteId: Long): Long {
        val remote = syncApi()
        val invoice = remote.getAcquisti(null).singleOrNull { it.id == remoteId }
            ?: throw IllegalStateException("Fattura fornitore cloud $remoteId non trovata.")
        val suppliers = remote.getFornitori().associate { it.id to identityFornitore(it) }
        val key = identityAcquisto(invoice, suppliers[invoice.fornitoreId])
        val localSuppliers = dao.fornitori().map { it.toModel() }
            .associate { it.id to identityFornitore(it) }
        return localDocuments("fatture-fornitore", DocumentoFornitore::class.java)
            .singleOrNull { identityAcquisto(it, localSuppliers[it.fornitoreId]) == key }?.id
            ?: throw IllegalStateException("La fattura fornitore ${invoice.numero} deve essere importata prima.")
    }

    private suspend fun resolveCloudCommercialTargetId(document: DocumentoCommerciale): Long {
        val sourceId = document.documentoConvertitoId
            ?: throw IllegalStateException("Il documento convertito non ha un identificativo.")
        return when {
            document.ddtCreato -> {
                val local = localDocuments("ddt", DocumentoTrasporto::class.java)
                    .singleOrNull { it.id == sourceId }
                    ?: throw IllegalStateException("Il DDT collegato deve essere sincronizzato prima.")
                syncApi().getDdt().singleOrNull { identityDdt(it) == identityDdt(local) }?.id
                    ?: throw IllegalStateException("Il DDT collegato deve essere sincronizzato prima.")
            }
            document.fatturaVenditaCreata -> resolveCloudFatturaId(sourceId)
            document.fatturaFornitoreRegistrata -> resolveCloudAcquistoId(sourceId)
            else -> throw IllegalStateException("Tipo di conversione non riconosciuto per il documento commerciale.")
        }
    }

    private suspend fun resolveLocalCommercialTargetId(document: DocumentoCommerciale): Long {
        val sourceId = document.documentoConvertitoId
            ?: throw IllegalStateException("Il documento convertito non ha un identificativo.")
        val remote = syncApi()
        return when {
            document.ddtCreato -> {
                val remoteDdt = remote.getDdt().singleOrNull { it.id == sourceId }
                    ?: throw IllegalStateException("Il DDT collegato cloud non è disponibile.")
                localDocuments("ddt", DocumentoTrasporto::class.java)
                    .singleOrNull { identityDdt(it) == identityDdt(remoteDdt) }?.id
                    ?: throw IllegalStateException("Il DDT collegato deve essere importato prima.")
            }
            document.fatturaVenditaCreata -> resolveLocalFatturaId(sourceId)
            document.fatturaFornitoreRegistrata -> resolveLocalAcquistoId(sourceId)
            else -> throw IllegalStateException("Tipo di conversione non riconosciuto per il documento commerciale.")
        }
    }

    private fun identityDdt(value: DocumentoTrasporto): String =
        "${value.tipo}:${value.serie}:${value.anno}:${value.numero}"

    private suspend fun mapPurchaseToCloud(invoice: DocumentoFornitore): DocumentoFornitore {
        val remoteId = resolveCloudAcquistoId(invoice.id)
        return invoice.copy(
            id = remoteId,
            fornitoreId = resolveCloudFornitoreId(invoice.fornitoreId),
            righe = invoice.righe.map { it.copy(fatturaId = remoteId) }
        )
    }

    private suspend fun mapPurchaseToLocal(invoice: DocumentoFornitore): DocumentoFornitore {
        val localId = resolveLocalAcquistoId(invoice.id)
        return invoice.copy(
            id = localId,
            fornitoreId = resolveLocalFornitoreId(invoice.fornitoreId),
            righe = invoice.righe.map { it.copy(fatturaId = localId) }
        )
    }

    suspend fun logout() {
        session.clear()
        api = null
    }

    private suspend fun requireRemote(operation: String) {
        check(!isLocal()) { "$operation non è disponibile in modalità locale; collegarsi al server cloud." }
    }

    private suspend fun <T : Any> localDocuments(type: String, clazz: Class<T>): List<T> =
        dao.documenti(type).map { gson.fromJson(it.json, clazz) }

    private suspend fun <T : Any> localDocument(type: String, id: Long, clazz: Class<T>): T? =
        dao.documento(type, id)?.let { gson.fromJson(it.json, clazz) }

    private suspend fun <T : Any> saveLocalDocument(
        type: String,
        document: T,
        withId: (Long) -> T
    ): T {
        val recordId = when (document) {
            is DocumentoFornitore -> document.id
            is DocumentoCommerciale -> document.id
            is DocumentoTrasporto -> document.id
            is VersamentoIva -> document.id
            else -> throw IllegalArgumentException("Tipo di documento locale non supportato.")
        }.takeIf { it > 0 } ?: ((dao.ultimoIdDocumento(type) ?: 0L) + 1L)
        val identified = withId(recordId)
        dao.salvaDocumento(DocumentoLocaleEntity(
            tipo = type,
            recordId = recordId,
            json = gson.toJson(identified)
        ))
        return identified
    }

    private fun Cliente.toEntity() = ClienteEntity(
        id = id,
        ragioneSociale = ragioneSociale.trim(),
        piva = piva.trim(),
        cf = cf.trim(),
        indirizzo = indirizzo.trim(),
        cap = cap.trim(),
        citta = citta.trim(),
        provincia = provincia.trim(),
        email = email.trim(),
        telefono = telefono.trim(),
        pec = pec.trim(),
        codiceDestinatario = codiceDestinatario.trim().uppercase(),
        nazione = nazione.trim().ifBlank { "IT" }.uppercase()
    )

    private fun ClienteEntity.toModel() = Cliente(
        id, ragioneSociale, piva, cf, indirizzo, cap, citta, provincia, email, telefono,
        pec, codiceDestinatario, nazione.ifBlank { "IT" }
    )

    private fun Prodotto.toEntity() = ProdottoEntity(
        id = id,
        codice = codice.trim(),
        descrizione = descrizione.trim(),
        prezzo = prezzo.toPlainString(),
        unitaMisura = unitaMisura.trim(),
        attivo = attivo
    )

    private fun ProdottoEntity.toModel() = Prodotto(
        id = id,
        codice = codice,
        descrizione = descrizione,
        prezzo = prezzo.toBigDecimal(),
        unitaMisura = unitaMisura,
        attivo = attivo
    )

    private fun Fornitore.toEntity() = FornitoreEntity(
        id = id,
        ragioneSociale = ragioneSociale.trim(),
        piva = piva.trim(),
        cf = cf.trim(),
        indirizzo = indirizzo.trim(),
        cap = cap.trim(),
        citta = citta.trim(),
        provincia = provincia.trim(),
        email = email.trim(),
        telefono = telefono.trim()
    )

    private fun FornitoreEntity.toModel() = Fornitore(
        id = id,
        ragioneSociale = ragioneSociale,
        piva = piva,
        cf = cf,
        indirizzo = indirizzo,
        cap = cap,
        citta = citta,
        provincia = provincia,
        email = email,
        telefono = telefono
    )

    private fun Fattura.toEntity() = FatturaEntity(
        id = id,
        numero = numero,
        anno = anno,
        data = data,
        emessaIl = emessaIl,
        pagataIl = pagataIl,
        clienteId = clienteId,
        clienteDenominazione = clienteDenominazione,
        stato = stato,
        statoFe = statoFe,
        feMessaggio = feMessaggio,
        pagamento = pagamento,
        note = note,
        imponibile = imponibile.toPlainString(),
        iva = iva.toPlainString(),
        totale = totale.toPlainString(),
        righeJson = gson.toJson(righe),
        scadenzeJson = gson.toJson(scadenze)
    )

    private fun FatturaRequest.toCloudInvoice(year: Int) = Fattura(
        anno = year,
        data = data,
        clienteId = clienteId,
        stato = "EMESSA",
        statoFe = "BOZZA",
        pagamento = pagamento.trim(),
        note = note.trim(),
        righe = righe.map {
            RigaFattura(
                descrizione = it.descrizione.trim(),
                quantita = it.quantita,
                prezzoUnitario = it.prezzoUnitario,
                scontoPercentuale = it.scontoPercentuale,
                aliquotaIva = it.aliquotaIva,
                naturaIva = it.naturaIva
            )
        }
    )

    private fun FatturaEntity.toModel() = Fattura(
        id = id,
        numero = numero,
        anno = anno,
        data = data,
        emessaIl = emessaIl,
        pagataIl = pagataIl,
        clienteId = clienteId,
        clienteDenominazione = clienteDenominazione,
        stato = stato,
        statoFe = statoFe,
        feMessaggio = feMessaggio,
        pagamento = pagamento,
        note = note,
        imponibile = imponibile.toBigDecimal(),
        iva = iva.toBigDecimal(),
        totale = totale.toBigDecimal(),
        righe = gson.fromJson(righeJson, Array<RigaFattura>::class.java)?.toList()
            ?: error("Le righe della fattura locale non sono leggibili."),
        scadenze = gson.fromJson(scadenzeJson, Array<ScadenzaFattura>::class.java)?.toList().orEmpty()
    )

    private fun parseDateTime(value: String): LocalDateTime? =
        runCatching { LocalDateTime.parse(value) }.getOrNull()
}
