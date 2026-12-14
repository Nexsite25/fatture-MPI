package com.pmi.fatture.data.api

import retrofit2.HttpException

object AuthErrorMapper {
    fun loginFailureMessage(error: Throwable): String {
        if (error is HttpException) {
            if (error.code() == 401 || error.code() == 403) {
                return "Token API non valido o non autorizzato."
            }
            return "Impossibile autenticarsi con il server (HTTP ${error.code()})."
        }
        return "Impossibile autenticarsi con il server: ${error.message ?: "errore sconosciuto"}"
    }

    fun isUnauthorized(error: Throwable): Boolean =
        error is HttpException && (error.code() == 401 || error.code() == 403)
}
