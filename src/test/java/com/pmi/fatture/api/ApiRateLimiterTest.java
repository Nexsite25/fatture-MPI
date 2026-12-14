package com.pmi.fatture.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiRateLimiterTest {

    @Test
    void bloccaOltreIlLimite() {
        ApiRateLimiter limiter = new ApiRateLimiter(3);
        assertTrue(limiter.allow("127.0.0.1"));
        assertTrue(limiter.allow("127.0.0.1"));
        assertTrue(limiter.allow("127.0.0.1"));
        assertFalse(limiter.allow("127.0.0.1"));
        assertTrue(limiter.allow("10.0.0.2"));
    }
}
