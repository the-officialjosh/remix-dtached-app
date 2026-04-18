package com.dtached.auth.application.service;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.auth.application.service.EncryptionService;

class EncryptionServiceTest {

    // Generate a valid 256-bit (32-byte) key for testing
    private static final String TEST_KEY = Base64.getEncoder().encodeToString(new byte[32]);

    // ─── Disabled encryption ───

    @Test
    void shouldPassthroughWhenDisabled() {
        EncryptionService service = new EncryptionService("");

        assertFalse(service.isEnabled());
        assertEquals("hello", service.encrypt("hello"));
        assertEquals("hello", service.decrypt("hello"));
    }

    @Test
    void shouldPassthroughNullWhenDisabled() {
        EncryptionService service = new EncryptionService("");

        assertNull(service.encrypt(null));
        assertNull(service.decrypt(null));
    }

    // ─── Enabled encryption ───

    @Test
    void shouldEncryptAndDecryptRoundTrip() {
        EncryptionService service = new EncryptionService(TEST_KEY);

        assertTrue(service.isEnabled());

        String encrypted = service.encrypt("secret data");
        assertNotEquals("secret data", encrypted);
        assertTrue(encrypted.startsWith("ENC:"));

        String decrypted = service.decrypt(encrypted);
        assertEquals("secret data", decrypted);
    }

    @Test
    void shouldHandleEmptyString() {
        EncryptionService service = new EncryptionService(TEST_KEY);

        String encrypted = service.encrypt("");
        String decrypted = service.decrypt(encrypted);

        assertEquals("", decrypted);
    }

    @Test
    void shouldReturnPlaintextIfNoEncPrefix() {
        EncryptionService service = new EncryptionService(TEST_KEY);

        assertEquals("legacy plain text", service.decrypt("legacy plain text"));
    }

    @Test
    void shouldReturnNullForNullInput() {
        EncryptionService service = new EncryptionService(TEST_KEY);

        assertNull(service.encrypt(null));
        assertNull(service.decrypt(null));
    }

    @Test
    void shouldProduceDifferentCiphertextEachTime() {
        EncryptionService service = new EncryptionService(TEST_KEY);

        String enc1 = service.encrypt("same input");
        String enc2 = service.encrypt("same input");

        assertNotEquals(enc1, enc2); // Random IV makes each encryption unique
        assertEquals(service.decrypt(enc1), service.decrypt(enc2));
    }

    // ─── Key validation ───

    @Test
    void shouldRejectWrongKeySize() {
        String shortKey = Base64.getEncoder().encodeToString(new byte[16]); // 128-bit, not 256
        assertThrows(IllegalArgumentException.class, () -> new EncryptionService(shortKey));
    }
}
