package com.pmi.fatture.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DownloadLimitsTest {

    @Test
    fun acceptsSmallPayload() {
        val body = "pdf-bytes".toByteArray().toResponseBody("application/pdf".toMediaType())
        val bytes = body.readBytesCapped(1024)
        assertEquals("pdf-bytes", String(bytes))
    }

    @Test
    fun rejectsOversizedPayload() {
        val payload = ByteArray(2048) { 1 }
        val body = payload.toResponseBody("application/pdf".toMediaType())
        assertThrows(IllegalStateException::class.java) {
            body.readBytesCapped(1024)
        }
    }
}
