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
                val carriesSmtpCredentials = path.endsWith("/smtp-settings")
                    || path.endsWith("/smtp-settings/test")
                if (carriesSmtpCredentials && !request.url.isHttps) {
                    throw IOException("La configurazione SMTP richiede una connessione HTTPS al server.")
                }
                val req = request.newBuilder()
                if (!token.isNullOrBlank()) {
                    req.addHeader("Authorization", "Bearer $token")
                }
                chain.proceed(req.build())
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.MINUTES)
            .writeTimeout(10, TimeUnit.MINUTES)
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
