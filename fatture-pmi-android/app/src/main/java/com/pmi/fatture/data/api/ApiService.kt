package com.pmi.fatture.data.api

import com.pmi.fatture.data.model.*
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
import okhttp3.RequestBody

/** Contratto REST per gli endpoint esposti dal backend desktop. */
interface ApiService {

    // Health (pubblico, senza Bearer)
    @GET("health")
    suspend fun health(): Map<String, String>

    @GET("health/ready")
    suspend fun healthReady(): Map<String, String>

    // Clienti
    @GET("clients")
    suspend fun getClienti(@Query("updated_since") updatedSince: String? = null): List<Cliente>

    @POST("clients")
    suspend fun createCliente(@Body c: Cliente): Cliente

    @PUT("clients/{id}")
    suspend fun updateCliente(@Path("id") id: Long, @Body c: Cliente): Cliente

    @DELETE("clients/{id}")
    suspend fun deleteCliente(@Path("id") id: Long)

    // Prodotti
    @GET("products")
    suspend fun getProdotti(@Query("updated_since") updatedSince: String? = null): List<Prodotto>

    @POST("products")
    suspend fun createProdotto(@Body prodotto: Prodotto): Prodotto

    @PUT("products/{id}")
    suspend fun updateProdotto(@Path("id") id: Long, @Body prodotto: Prodotto): Prodotto

    @DELETE("products/{id}")
    suspend fun deleteProdotto(@Path("id") id: Long)

    // Fornitori
    @GET("suppliers")
    suspend fun getFornitori(@Query("updated_since") updatedSince: String? = null): List<Fornitore>

    @POST("suppliers")
    suspend fun createFornitore(@Body fornitore: Fornitore): Fornitore

    @PUT("suppliers/{id}")
    suspend fun updateFornitore(@Path("id") id: Long, @Body fornitore: Fornitore): Fornitore

    @DELETE("suppliers/{id}")
    suspend fun deleteFornitore(@Path("id") id: Long)

    // Fatture (senza page= resta lista completa; con page= envelope paginato lato server)
    @GET("invoices")
    suspend fun getFatture(
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("status") status: String? = null,
        @Query("updated_since") updatedSince: String? = null
    ): List<Fattura>

    @GET("invoices/{id}")
    suspend fun getFattura(@Path("id") id: Long): Fattura

    @POST("invoices")
    suspend fun createFattura(@Body f: Fattura): Fattura

    @POST("invoices/preview")
    suspend fun previewFattura(@Body f: Fattura): InvoicePreviewResponse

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

    @Streaming
    @GET("invoices/{id}/fatturapa")
    suspend fun downloadFatturaPa(@Path("id") id: Long): ResponseBody

    @PATCH("invoices/{id}/fe-status")
    suspend fun updateFatturaFeStatus(
        @Path("id") id: Long,
        @Body body: Map<String, String>
    ): Fattura

    @POST("invoices/{id}/email")
    suspend fun sendInvoiceEmail(@Path("id") id: Long): Map<String, String>

    // Acquisti (documenti fornitore)
    @GET("supplier-invoices")
    suspend fun getAcquisti(
        @Query("tipo") tipo: String? = null,
        @Query("updated_since") updatedSince: String? = null
    ): List<DocumentoFornitore>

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
    suspend fun getDocumentiCommerciali(
        @Query("updated_since") updatedSince: String? = null
    ): List<DocumentoCommerciale>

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
    suspend fun getDdt(@Query("updated_since") updatedSince: String? = null): List<DocumentoTrasporto>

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

    @GET("inventory")
    suspend fun getInventory(): List<Giacenza>

    @POST("inventory/rebuild")
    suspend fun rebuildInventory(): InventoryRebuildResult

    @Streaming
    @GET("database/backup")
    suspend fun downloadDatabaseBackup(): ResponseBody

    @POST("database/restore")
    suspend fun restoreDatabaseBackup(@Body backup: RequestBody): Map<String, String>

    @GET("company-settings")
    suspend fun getCompanySettings(): AziendaSettings

    @PUT("company-settings")
    suspend fun updateCompanySettings(@Body settings: AziendaSettings): AziendaSettings

    @PUT("smtp-settings")
    suspend fun updateSmtpSettings(@Body settings: SmtpSettingsRequest): SmtpSettingsResponse

    @POST("smtp-settings/test")
    suspend fun testSmtpSettings(@Body settings: TestSmtpRequest): Map<String, String>

}
