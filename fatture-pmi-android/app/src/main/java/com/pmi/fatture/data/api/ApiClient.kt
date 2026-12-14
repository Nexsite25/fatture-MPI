package com.pmi.fatture.data.api

import java.io.IOException
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    fun build(baseUrl: String, token: String?): ApiService {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val path = request.url.encodedPath
                val databaseBackup = path.endsWith("/database/backup")
                    || path.endsWith("/database/restore")
                val carriesSmtpCredentials = path.endsWith("/smtp-settings")
                    || path.endsWith("/smtp-settings/test")
                if (carriesSmtpCredentials && !request.url.isHttps) {
                    throw IOException("La configurazione SMTP richiede una connessione HTTPS al server.")
                }
                val req = request.newBuilder()
                if (!token.isNullOrBlank()) {
                    req.addHeader("Authorization", "Bearer $token")
                }
                val requestChain = if (databaseBackup) {
                    chain.withReadTimeout(5, TimeUnit.MINUTES)
                        .withWriteTimeout(5, TimeUnit.MINUTES)
                } else {
                    chain
                }
                try {
                    requestChain.proceed(req.build())
                } catch (io: IOException) {
                    throw IOException(
                        "Nessuna connessione di rete o server non raggiungibile. Verificare Wi‑Fi/dati e riprovare.",
                        io
                    )
                }
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(apiBaseUrl(baseUrl))
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }

    private fun apiBaseUrl(url: String): String {
        val base = RemoteServerUrl.normalize(url).trimEnd('/')
        return if (base.endsWith("/api/v1")) "$base/" else "$base/api/v1/"
    }
}
