package com.pmi.fatture.config;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Set;

/** Cifratura locale AES-GCM per valori sensibili in config.properties. */
public final class SecretCodec {
    private static final String PREFIX = "ENC:";
    private static final Path KEY_FILE = Path.of(System.getProperty("user.home"), ".fatturazione", "secrets.key");
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecretCodec() {
    }

    public static boolean isEncrypted(String value) {
        return value != null && value.startsWith(PREFIX);
    }

    public static String protect(String plain) {
        if (plain == null || plain.isEmpty() || isEncrypted(plain)) return plain == null ? "" : plain;
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, loadOrCreateKey(), new GCMParameterSpec(128, iv));
            byte[] cipherText = cipher.doFinal(plain.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            ByteBuffer buffer = ByteBuffer.allocate(iv.length + cipherText.length);
            buffer.put(iv);
            buffer.put(cipherText);
            return PREFIX + Base64.getEncoder().encodeToString(buffer.array());
        } catch (Exception e) {
            throw new IllegalStateException("Impossibile cifrare il segreto: " + e.getMessage(), e);
        }
    }

    public static String reveal(String stored) {
        if (stored == null || stored.isEmpty()) return "";
        if (!isEncrypted(stored)) return stored;
        try {
            byte[] payload = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
            byte[] iv = new byte[12];
            byte[] cipherText = new byte[payload.length - 12];
            System.arraycopy(payload, 0, iv, 0, 12);
            System.arraycopy(payload, 12, cipherText, 0, cipherText.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, loadOrCreateKey(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(cipherText), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("Impossibile decifrare il segreto: " + e.getMessage(), e);
        }
    }

    private static SecretKey loadOrCreateKey() throws Exception {
        Files.createDirectories(KEY_FILE.getParent());
        if (!Files.exists(KEY_FILE)) {
            KeyGenerator generator = KeyGenerator.getInstance("AES");
            generator.init(128);
            SecretKey key = generator.generateKey();
            Files.write(KEY_FILE, key.getEncoded());
            try {
                Files.setPosixFilePermissions(KEY_FILE, Set.of(
                        PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
            } catch (UnsupportedOperationException ignored) {
            }
            return key;
        }
        byte[] encoded = Files.readAllBytes(KEY_FILE);
        return new SecretKeySpec(encoded, "AES");
    }
}
