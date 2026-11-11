package com.pmi.fatture.api;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public final class ApiSecurity {
    private ApiSecurity() {
    }

    public static String generateToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static boolean authorized(String authorization, String expectedToken) {
        if (authorization == null || expectedToken == null
                || authorization.length() > 128
                || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) return false;
        byte[] provided = authorization.substring(7).getBytes(StandardCharsets.UTF_8);
        byte[] expected = expectedToken.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(provided, expected);
    }
}
