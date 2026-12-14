package com.pmi.fatture.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecretCodecTest {

    @Test
    void roundTrip() {
        String plain = "smtp-secret-123";
        String encrypted = SecretCodec.protect(plain);
        assertTrue(SecretCodec.isEncrypted(encrypted));
        assertEquals(plain, SecretCodec.reveal(encrypted));
    }

    @Test
    void plaintextPassThrough() {
        assertEquals("plain", SecretCodec.reveal("plain"));
    }
}
