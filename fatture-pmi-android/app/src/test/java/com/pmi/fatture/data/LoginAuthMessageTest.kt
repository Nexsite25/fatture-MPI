package com.pmi.fatture.data

import com.pmi.fatture.data.api.AuthErrorMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class LoginAuthMessageTest {

    @Test
    fun unauthorizedMapsToTokenMessage() {
        val http = HttpException(Response.error<Unit>(401, okhttp3.ResponseBody.create(null, "")))
        assertEquals("Token API non valido o non autorizzato.", AuthErrorMapper.loginFailureMessage(http))
    }

    @Test
    fun forbiddenMapsToTokenMessage() {
        val http = HttpException(Response.error<Unit>(403, okhttp3.ResponseBody.create(null, "")))
        assertEquals("Token API non valido o non autorizzato.", AuthErrorMapper.loginFailureMessage(http))
    }

    @Test
    fun otherHttpKeepsGenericAuthFailure() {
        val http = HttpException(Response.error<Unit>(500, okhttp3.ResponseBody.create(null, "")))
        assertTrue(AuthErrorMapper.loginFailureMessage(http).contains("HTTP 500"))
    }
}
