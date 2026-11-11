package com.pmi.fatture.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RemoteServerUrlTest {

    @Test
    fun `adds trailing slash to secure cloud URL`() {
        assertEquals(
            "https://api.example.it/gestion/",
            RemoteServerUrl.normalize(" https://api.example.it/gestion ")
        )
    }

    @Test
    fun `allows cleartext only for local development hosts`() {
        assertEquals("http://localhost:8080/", RemoteServerUrl.normalize("http://localhost:8080"))
        assertEquals("http://10.0.2.2:8080/", RemoteServerUrl.normalize("http://10.0.2.2:8080"))
    }

    @Test
    fun `rejects insecure remote URLs`() {
        assertThrows(IllegalArgumentException::class.java) {
            RemoteServerUrl.normalize("http://api.example.it")
        }
    }

    @Test
    fun `rejects embedded credentials and URL parameters`() {
        listOf(
            "https://user:password@api.example.it",
            "https://api.example.it?token=secret",
            "https://api.example.it/#fragment"
        ).forEach { value ->
            assertThrows(IllegalArgumentException::class.java) {
                RemoteServerUrl.normalize(value)
            }
        }
    }
}
