package com.pmi.fatture.data.api

import com.pmi.fatture.data.model.*
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.DELETE
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming
import okhttp3.ResponseBody

/** Contratto REST per gli endpoint esposti dal backend desktop. */
interface ApiService {

    // Auth
    @GET("health")
    suspend fun health(): Map<String, String>

    // Clienti
    @GET("clients")
    suspend fun getClienti(): List<Cliente>

    @POST("clients")
    suspend fun createCliente(@Body c: Cliente): Cliente

    @PUT("clients/{id}")
    suspend fun updateCliente(@Path("id") id: Long, @Body c: Cliente): Cliente

    @DELETE("clients/{id}")
    suspend fun deleteCliente(@Path("id") id: Long)

    // Prodotti
    @GET("products")
    suspend fun getProdotti(): List<Prodotto>

    @POST("products")
    suspend fun createProdotto(@Body prodotto: Prodotto): Prodotto

    @PUT("products/{id}")
    suspend fun updateProdotto(@Path("id") id: Long, @Body prodotto: Prodotto): Prodotto

    @DELETE("products/{id}")
    suspend fun deleteProdotto(@Path("id") id: Long)

    // Fornitori
    @GET("suppliers")
    suspend fun getFornitori(): List<Fornitore>

    @POST("suppliers")
    suspend fun createFornitore(@Body fornitore: Fornitore): Fornitore

    @PUT("suppliers/{id}")
    suspend fun updateFornitore(@Path("id") id: Long, @Body fornitore: Fornitore): Fornitore

    @DELETE("suppliers/{id}")
    suspend fun deleteFornitore(@Path("id") id: Long)

    // Fatture
    @GET("invoices")
    suspend fun getFatture(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 100,
        @Query("q") q: String? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("fromTime") fromTime: String? = null,
        @Query("toTime") toTime: String? = null,
        @Query("status") status: String? = null,
        @Query("sort") sort: String? = null,
        @Query("lines") lines: Boolean? = null
    ): InvoicePage

    @GET("invoices/{id}")
    suspend fun getFattura(@Path("id") id: Long): Fattura

    @POST("invoices")
    suspend fun createFattura(@Body f: Fattura): Fattura

    @PUT("invoices/{id}")
    suspend fun updateFattura(@Path("id") id: Long, @Body f: Fattura): Fattura

    @DELETE("invoices/{id}")
    suspend fun deleteFattura(@Path("id") id: Long)

    @PATCH("invoices/{id}/payment")
    suspend fun updateFatturaStato(
        @Path("id") id: Long,
        @Body body: UpdatePaymentRequest
    ): Fattura

    @Streaming
    @GET("invoices/{id}/pdf")
    suspend fun downloadInvoicePdf(@Path("id") id: Long): ResponseBody

    @POST("invoices/{id}/email")
    suspend fun sendInvoiceEmail(@Path("id") id: Long): Map<String, String>

    // Acquisti (documenti fornitore)
    @GET("supplier-invoices")
    suspend fun getAcquisti(@Query("tipo") tipo: String? = null): List<DocumentoFornitore>

    @POST("supplier-invoices")
    suspend fun createAcquisto(@Body invoice: FatturaFornitoreRequest): DocumentoFornitore

    @GET("supplier-invoices/{id}")
    suspend fun getAcquisto(@Path("id") id: Long): DocumentoFornitore

    @PUT("supplier-invoices/{id}")
    suspend fun updateAcquisto(
        @Path("id") id: Long,
        @Body invoice: FatturaFornitoreRequest
    ): DocumentoFornitore

    @DELETE("supplier-invoices/{id}")
    suspend fun deleteAcquisto(@Path("id") id: Long)

    @PATCH("supplier-invoices/{id}/payment")
    suspend fun updateAcquistoPagamento(
        @Path("id") id: Long,
        @Body body: UpdatePaymentRequest
    ): DocumentoFornitore

    // Preventivi e ordini commerciali
    @GET("commercial-documents")
    suspend fun getDocumentiCommerciali(): List<DocumentoCommerciale>

    @POST("commercial-documents")
    suspend fun createDocumentoCommerciale(@Body documento: DocumentoCommerciale): DocumentoCommerciale

    @GET("commercial-documents/{id}")
    suspend fun getDocumentoCommerciale(@Path("id") id: Long): DocumentoCommerciale

    @PUT("commercial-documents/{id}")
    suspend fun updateDocumentoCommerciale(
        @Path("id") id: Long,
        @Body documento: DocumentoCommerciale
    ): DocumentoCommerciale

    @DELETE("commercial-documents/{id}")
    suspend fun deleteDocumentoCommerciale(@Path("id") id: Long)

    @POST("commercial-documents/{id}/convert/{target}")
    suspend fun convertiDocumentoCommerciale(
        @Path("id") id: Long,
        @Path("target") target: String,
        @Body details: Map<String, String> = emptyMap()
    ): Map<String, Long>

    // Documenti di trasporto
    @GET("delivery-notes")
    suspend fun getDdt(): List<DocumentoTrasporto>

    @POST("delivery-notes")
    suspend fun createDdt(@Body documento: DocumentoTrasporto): DocumentoTrasporto

    @GET("delivery-notes/{id}")
    suspend fun getDdt(@Path("id") id: Long): DocumentoTrasporto

    @PUT("delivery-notes/{id}")
    suspend fun updateDdt(
        @Path("id") id: Long,
        @Body documento: DocumentoTrasporto
    ): DocumentoTrasporto

    @DELETE("delivery-notes/{id}")
    suspend fun deleteDdt(@Path("id") id: Long)

    @Streaming
    @GET("delivery-notes/{id}/pdf")
    suspend fun downloadDdtPdf(@Path("id") id: Long): ResponseBody

    @Streaming
    @GET("commercial-documents/{id}/pdf")
    suspend fun downloadCommercialPdf(@Path("id") id: Long): ResponseBody

    @POST("delivery-notes/{id}/credit-note")
    suspend fun createCreditNote(
        @Path("id") id: Long,
        @Body body: CreditNoteRequest
    ): Map<String, Long>

    @POST("delivery-notes/{id}/generate-invoice")
    suspend fun generateInvoiceFromDdt(@Path("id") id: Long): Map<String, Long>

    @POST("delivery-notes/{id}/link-invoice")
    suspend fun linkInvoiceToDdt(
        @Path("id") id: Long,
        @Body body: LinkInvoiceRequest
    ): DocumentoTrasporto

    @POST("delivery-notes/{id}/unlink-invoice")
    suspend fun unlinkInvoiceFromDdt(
        @Path("id") id: Long,
        @Body body: LinkInvoiceRequest = LinkInvoiceRequest()
    ): DocumentoTrasporto

    @POST("delivery-notes/{id}/duplicate")
    suspend fun duplicateDdt(@Path("id") id: Long): DocumentoTrasporto

    @POST("commercial-documents/{id}/duplicate")
    suspend fun duplicateCommercial(@Path("id") id: Long): DocumentoCommerciale

    @GET("delivery-notes/{id}/attachments")
    suspend fun listDdtAttachments(@Path("id") id: Long): List<AllegatoMeta>

    @POST("delivery-notes/{id}/attachments")
    suspend fun uploadDdtAttachment(
        @Path("id") id: Long,
        @Body body: AllegatoUpload
    ): List<AllegatoMeta>

    @GET("delivery-notes/{docId}/attachments/{id}")
    suspend fun downloadDdtAttachment(
        @Path("docId") docId: Long,
        @Path("id") id: Long
    ): AllegatoPayload

    @DELETE("delivery-notes/{docId}/attachments/{id}")
    suspend fun deleteDdtAttachment(
        @Path("docId") docId: Long,
        @Path("id") id: Long
    )

    @GET("commercial-documents/{id}/attachments")
    suspend fun listCommercialAttachments(@Path("id") id: Long): List<AllegatoMeta>

    @POST("commercial-documents/{id}/attachments")
    suspend fun uploadCommercialAttachment(
        @Path("id") id: Long,
        @Body body: AllegatoUpload
    ): List<AllegatoMeta>

    @GET("commercial-documents/{docId}/attachments/{id}")
    suspend fun downloadCommercialAttachment(
        @Path("docId") docId: Long,
        @Path("id") id: Long
    ): AllegatoPayload

    @DELETE("commercial-documents/{docId}/attachments/{id}")
    suspend fun deleteCommercialAttachment(
        @Path("docId") docId: Long,
        @Path("id") id: Long
    )

    // IVA
    @GET("vat-payments")
    suspend fun getVersamentiIva(@Query("year") anno: Int): List<VersamentoIva>

    @GET("vat-payments")
    suspend fun getAllVersamentiIva(@Query("all") all: Boolean = true): List<VersamentoIva>

    @POST("vat-payments")
    suspend fun createVersamentoIva(@Body versamento: VersamentoIva): VersamentoIva

    @GET("vat-payments/{id}")
    suspend fun getVersamentoIva(@Path("id") id: Long): VersamentoIva

    @PUT("vat-payments/{id}")
    suspend fun updateVersamentoIva(
        @Path("id") id: Long,
        @Body versamento: VersamentoIva
    ): VersamentoIva

    @DELETE("vat-payments/{id}")
    suspend fun deleteVersamentoIva(@Path("id") id: Long)

    @GET("vat-report")
    suspend fun getRiepilogoIva(
        @Query("year") anno: Int,
        @Query("period") periodo: String
    ): List<RiepilogoIva>

    @GET("dashboard")
    suspend fun getDashboard(): DashboardSummary

    @GET("dashboard/annual")
    suspend fun getDashboardAnnual(@Query("year") year: Int): DashboardAnnual

    @GET("dashboard/customers")
    suspend fun getDashboardCustomers(
        @Query("year") year: Int,
        @Query("month") month: Int = 0,
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20,
        @Query("metric") metric: String = "OVERDUE"
    ): CustomerInsightPage

    @GET("company-settings")
    suspend fun getCompanySettings(): AziendaSettings

    @PUT("company-settings")
    suspend fun updateCompanySettings(@Body settings: AziendaSettings): AziendaSettings

    @PUT("smtp-settings")
    suspend fun updateSmtpSettings(@Body settings: SmtpSettingsRequest): SmtpSettingsResponse

    @POST("smtp-settings/test")
    suspend fun testSmtpSettings(@Body settings: TestSmtpRequest): Map<String, String>

    @POST("import/sql")
    suspend fun importSql(@Body body: RequestBody): ImportEsito

}

data class ImportEsito(
    val imported: Long = 0,
    val skipped: Long = 0,
    val messages: List<String> = emptyList()
)

data class CreditNoteRequest(
    val causale: String,
    val note: String = "",
    val righe: List<CreditNoteLineRequest>
)

data class CreditNoteLineRequest(
    val ddtRigaId: Long,
    val quantita: java.math.BigDecimal
)

data class LinkInvoiceRequest(
    val fatturaId: Long = 0
)

data class AllegatoMeta(
    val id: Long = 0,
    val documentoId: Long = 0,
    val nomeFile: String = "",
    val tipoMime: String = ""
)

data class AllegatoUpload(
    val nomeFile: String,
    val tipoMime: String,
    val contenutoBase64: String
)

data class AllegatoPayload(
    val id: Long = 0,
    val documentoId: Long = 0,
    val nomeFile: String = "",
    val tipoMime: String = "",
    val contenutoBase64: String = ""
)
