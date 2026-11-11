package com.pmi.fatture.data.api

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

object RemoteServerUrl {

    fun normalize(value: String): String {
        val input = value.trim()
        val uri = try {
            URI(input)
        } catch (e: URISyntaxException) {
            throw IllegalArgumentException("Inserire un URL server valido.", e)
        }

        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val host = uri.host?.removePrefix("[")?.removeSuffix("]")?.lowercase(Locale.ROOT)
        if (host.isNullOrBlank() || uri.userInfo != null || uri.rawQuery != null || uri.rawFragment != null) {
            throw IllegalArgumentException("L'URL deve indicare un server valido senza credenziali o parametri.")
        }

        val isLoopback = host == "localhost" ||
            host == "127.0.0.1" ||
            host == "::1" ||
            host == "10.0.2.2"
        if (scheme != "https" && !(scheme == "http" && isLoopback)) {
            throw IllegalArgumentException("Usare HTTPS; HTTP è consentito solo per localhost in sviluppo.")
        }

        return if (uri.path.orEmpty().endsWith("/")) input else "$input/"
    }
}
