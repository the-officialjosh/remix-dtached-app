package com.dtached.service;

import com.dtached.model.Player;
import com.dtached.model.User;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocuSignServiceTest {

    @Mock private PlayerRepository playerRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private DocuSignService docuSignService;

    @BeforeEach
    void setUp() {
        // Set placeholder values by default
        ReflectionTestUtils.setField(docuSignService, "integrationKey", "placeholder");
        ReflectionTestUtils.setField(docuSignService, "userId", "placeholder");
        ReflectionTestUtils.setField(docuSignService, "accountId", "placeholder");
        ReflectionTestUtils.setField(docuSignService, "templateId", "placeholder");
        ReflectionTestUtils.setField(docuSignService, "webhookSecret", "test-secret");
    }

    @Test
    void isConfigured_returnsFalse_whenPlaceholderValues() {
        assertFalse(docuSignService.isConfigured());
    }

    @Test
    void isConfigured_returnsTrue_whenAllValuesSet() {
        ReflectionTestUtils.setField(docuSignService, "integrationKey", "real-key-123");
        ReflectionTestUtils.setField(docuSignService, "userId", "real-user-456");
        ReflectionTestUtils.setField(docuSignService, "accountId", "real-account-789");
        ReflectionTestUtils.setField(docuSignService, "templateId", "real-template-abc");
        ReflectionTestUtils.setField(docuSignService, "rsaPrivateKeyBytes", new byte[]{1, 2, 3});

        assertTrue(docuSignService.isConfigured());
    }

    @Test
    void createEnvelopeAndGetSigningUrl_throwsWhenNotConfigured() {
        Player player = Player.builder().id(1L).firstName("Test").lastName("Player").build();

        assertThrows(IllegalStateException.class,
                () -> docuSignService.createEnvelopeAndGetSigningUrl(player, "http://localhost/callback"));
    }

    @Test
    void handleWebhook_rejectsMissingSecret() {
        ReflectionTestUtils.setField(docuSignService, "webhookSecret", "");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> docuSignService.handleWebhook("{}", "signature"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void handleWebhook_rejectsNullSecret() {
        ReflectionTestUtils.setField(docuSignService, "webhookSecret", null);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> docuSignService.handleWebhook("{}", "signature"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void handleWebhook_rejectsInvalidHmac() {
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"abc\",\"envelopeSummary\":{\"status\":\"completed\"}}}";
        String badHmac = Base64.getEncoder().encodeToString("definitely-not-valid".getBytes());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> docuSignService.handleWebhook(payload, badHmac));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void handleWebhook_updatesPlayerToSigned() {
        String envelopeId = "env-123";
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"" + envelopeId + "\",\"envelopeSummary\":{\"status\":\"completed\"}}}";
        String hmac = computeHmac(payload, "test-secret");

        Player player = Player.builder().id(1L).firstName("Test").lastName("Player")
                .waiverEnvelopeId(envelopeId).waiverStatus("SENT").build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.handleWebhook(payload, hmac);

        assertEquals("SIGNED", player.getWaiverStatus());
        assertNotNull(player.getWaiverSignedAt());
        verify(playerRepository).save(player);
    }

    @Test
    void handleWebhook_updatesPlayerToDeclined() {
        String envelopeId = "env-456";
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"" + envelopeId + "\",\"envelopeSummary\":{\"status\":\"declined\"}}}";
        String hmac = computeHmac(payload, "test-secret");

        Player player = Player.builder().id(2L).firstName("Test").lastName("Player")
                .waiverEnvelopeId(envelopeId).waiverStatus("SENT").build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.handleWebhook(payload, hmac);

        assertEquals("DECLINED", player.getWaiverStatus());
        assertNull(player.getWaiverSignedAt());
        verify(playerRepository).save(player);
    }

    @Test
    void handleWebhook_ignoresUnknownEnvelope() {
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"unknown-env\",\"envelopeSummary\":{\"status\":\"completed\"}}}";
        String hmac = computeHmac(payload, "test-secret");

        when(playerRepository.findByWaiverEnvelopeId("unknown-env")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> docuSignService.handleWebhook(payload, hmac));
        verify(playerRepository, never()).save(any());
    }

    @Test
    void handleWebhook_updatesPlayerToVoided() {
        String envelopeId = "env-789";
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"" + envelopeId + "\",\"envelopeSummary\":{\"status\":\"voided\"}}}";
        String hmac = computeHmac(payload, "test-secret");

        Player player = Player.builder().id(3L).firstName("Test").lastName("Player")
                .waiverEnvelopeId(envelopeId).waiverStatus("SENT").build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.handleWebhook(payload, hmac);

        assertEquals("VOIDED", player.getWaiverStatus());
        verify(playerRepository).save(player);
    }

    @Test
    void handleWebhook_skipsSaveForUnrecognizedStatus() {
        String envelopeId = "env-xxx";
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"" + envelopeId + "\",\"envelopeSummary\":{\"status\":\"processing\"}}}";
        String hmac = computeHmac(payload, "test-secret");

        Player player = Player.builder().id(4L).firstName("Test").lastName("Player")
                .waiverEnvelopeId(envelopeId).waiverStatus("SENT").build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));

        docuSignService.handleWebhook(payload, hmac);

        assertEquals("SENT", player.getWaiverStatus()); // Unchanged
    }

    @Test
    void handleWebhook_shouldSkipAlreadySignedPlayer() {
        String envelopeId = "env-idempotent-signed";
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"" + envelopeId + "\",\"envelopeSummary\":{\"status\":\"completed\"}}}";
        String hmac = computeHmac(payload, "test-secret");

        LocalDateTime originalSignedAt = LocalDateTime.of(2025, 6, 1, 12, 0);
        Player player = Player.builder().id(10L).firstName("Test").lastName("Player")
                .waiverEnvelopeId(envelopeId).waiverStatus("SIGNED")
                .waiverSignedAt(originalSignedAt).build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));

        docuSignService.handleWebhook(payload, hmac);

        // Should NOT update waiverSignedAt or call save
        assertEquals("SIGNED", player.getWaiverStatus());
        assertEquals(originalSignedAt, player.getWaiverSignedAt());
        verify(playerRepository, never()).save(any());
    }

    @Test
    void handleWebhook_shouldSkipAlreadyDeclinedPlayer() {
        String envelopeId = "env-idempotent-declined";
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"" + envelopeId + "\",\"envelopeSummary\":{\"status\":\"declined\"}}}";
        String hmac = computeHmac(payload, "test-secret");

        Player player = Player.builder().id(11L).firstName("Test").lastName("Player")
                .waiverEnvelopeId(envelopeId).waiverStatus("DECLINED").build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));

        docuSignService.handleWebhook(payload, hmac);

        // Should NOT call save
        assertEquals("DECLINED", player.getWaiverStatus());
        assertNull(player.getWaiverSignedAt());
        verify(playerRepository, never()).save(any());
    }

    @Test
    void handleWebhook_updatesPlayerToExpired() {
        String envelopeId = "env-expired";
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"" + envelopeId + "\",\"envelopeSummary\":{\"status\":\"expired\"}}}";
        String hmac = computeHmac(payload, "test-secret");

        Player player = Player.builder().id(5L).firstName("Test").lastName("Player")
                .waiverEnvelopeId(envelopeId).waiverStatus("SENT").build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.handleWebhook(payload, hmac);

        assertEquals("EXPIRED", player.getWaiverStatus());
        verify(playerRepository).save(player);
    }

    @Test
    void handleWebhook_shouldSkipAlreadyExpiredPlayer() {
        String envelopeId = "env-idempotent-expired";
        String payload = "{\"event\":\"envelope-completed\",\"data\":{\"envelopeId\":\"" + envelopeId + "\",\"envelopeSummary\":{\"status\":\"expired\"}}}";
        String hmac = computeHmac(payload, "test-secret");

        Player player = Player.builder().id(12L).firstName("Test").lastName("Player")
                .waiverEnvelopeId(envelopeId).waiverStatus("EXPIRED").build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));

        docuSignService.handleWebhook(payload, hmac);

        assertEquals("EXPIRED", player.getWaiverStatus());
        verify(playerRepository, never()).save(any());
    }

    @Test
    void createEnvelopeAndGetSigningUrl_throwsWhenPlayerHasNoUser() {
        // Configure DocuSign as "active" so it doesn't fail the isConfigured() check
        ReflectionTestUtils.setField(docuSignService, "integrationKey", "real-key-123");
        ReflectionTestUtils.setField(docuSignService, "userId", "real-user-456");
        ReflectionTestUtils.setField(docuSignService, "accountId", "real-account-789");
        ReflectionTestUtils.setField(docuSignService, "templateId", "real-template-abc");
        ReflectionTestUtils.setField(docuSignService, "rsaPrivateKeyBytes", new byte[]{1, 2, 3});

        Player player = Player.builder().id(99L).firstName("Orphan").lastName("Player").build();
        // player.getUser() is null

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> docuSignService.createEnvelopeAndGetSigningUrl(player, "http://localhost/callback"));
        assertTrue(ex.getMessage().contains("no linked user"));
    }

    // ─── getPlayerByEmail() ───

    @Test
    void getPlayerByEmail_returnsPlayer_whenUserAndPlayerExist() {
        User user = User.builder().id(1L).email("player@test.com").build();
        Player player = Player.builder().id(10L).firstName("Test").lastName("Player").build();
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(player));

        Player result = docuSignService.getPlayerByEmail("player@test.com");

        assertEquals(player, result);
    }

    @Test
    void getPlayerByEmail_throwsRuntimeException_whenUserNotFound() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> docuSignService.getPlayerByEmail("nobody@test.com"));
        assertTrue(ex.getMessage().contains("User not found"));
    }

    @Test
    void getPlayerByEmail_throwsRuntimeException_whenPlayerProfileMissing() {
        User user = User.builder().id(99L).email("noProfile@test.com").build();
        when(userRepository.findByEmail("noProfile@test.com")).thenReturn(Optional.of(user));
        when(playerRepository.findFirstByUserId(99L)).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> docuSignService.getPlayerByEmail("noProfile@test.com"));
        assertTrue(ex.getMessage().contains("No player profile found"));
    }

    private String computeHmac(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
