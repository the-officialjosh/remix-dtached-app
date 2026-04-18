package com.dtached.auth.application.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * AES-256-GCM encryption service for sensitive data at rest.
 * Encrypts values like TOTP secrets before storing in the database.
 */
@Service
@Slf4j
public class EncryptionService {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_TAG_LENGTH = 128; // bits
    private static final int IV_LENGTH = 12; // bytes

    private final SecretKeySpec key;
    private final boolean enabled;

    public EncryptionService(
            @Value("${app.encryption.key:}") String base64Key
    ) {
        if (base64Key != null && !base64Key.isBlank()) {
            byte[] keyBytes = Base64.getDecoder().decode(base64Key);
            if (keyBytes.length != 32) {
                throw new IllegalArgumentException("Encryption key must be 256 bits (32 bytes) encoded as Base64");
            }
            this.key = new SecretKeySpec(keyBytes, "AES");
            this.enabled = true;
            log.info("🔒 Encryption service initialized with AES-256-GCM");
        } else {
            this.key = null;
            this.enabled = false;
            log.warn("⚠️ Encryption key not configured — sensitive data will NOT be encrypted at rest");
        }
    }

    /**
     * Encrypt plaintext.
     * Returns Base64-encoded string: IV (12 bytes) + ciphertext + GCM tag.
     * If encryption is disabled, returns the plaintext as-is.
     */
    public String encrypt(String plaintext) {
        if (!enabled || plaintext == null) return plaintext;
        try {
            byte[] iv = new byte[IV_LENGTH];
            new SecureRandom().nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_LENGTH, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes());

            // Prefix IV to ciphertext
            byte[] combined = new byte[IV_LENGTH + ciphertext.length];
            System.arraycopy(iv, 0, combined, 0, IV_LENGTH);
            System.arraycopy(ciphertext, 0, combined, IV_LENGTH, ciphertext.length);

            return "ENC:" + Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            log.error("Encryption failed", e);
            throw new RuntimeException("Encryption failed", e);
        }
    }

    /**
     * Decrypt ciphertext.
     * Expects Base64-encoded string prefixed with "ENC:".
     * If the value doesn't have the prefix, it's assumed to be plaintext (backwards compatible).
     */
    public String decrypt(String ciphertext) {
        if (!enabled || ciphertext == null) return ciphertext;
        if (!ciphertext.startsWith("ENC:")) return ciphertext; // Not encrypted (legacy data)

        try {
            byte[] combined = Base64.getDecoder().decode(ciphertext.substring(4));
            byte[] iv = new byte[IV_LENGTH];
            byte[] encrypted = new byte[combined.length - IV_LENGTH];
            System.arraycopy(combined, 0, iv, 0, IV_LENGTH);
            System.arraycopy(combined, IV_LENGTH, encrypted, 0, encrypted.length);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_LENGTH, iv));
            return new String(cipher.doFinal(encrypted));
        } catch (Exception e) {
            log.error("Decryption failed", e);
            throw new RuntimeException("Decryption failed", e);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }
}
