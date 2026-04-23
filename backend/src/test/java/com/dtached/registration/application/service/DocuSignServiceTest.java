package com.dtached.registration.application.service;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.player.application.service.PlayerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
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
    @Mock private PlayerService playerService;
    @Mock private DocuSignTokenCache tokenCache;

    private DocuSignCredentials credentials;
    private DocuSignEnvelopeService envelopeService;
    private DocuSignService docuSignService;

    @BeforeEach
    void setUp() {
        // Real credentials instance so ReflectionTestUtils can set @Value fields.
        credentials = new DocuSignCredentials();
        ReflectionTestUtils.setField(credentials, "integrationKey", "placeholder");
        ReflectionTestUtils.setField(credentials, "userId", "placeholder");
        ReflectionTestUtils.setField(credentials, "accountId", "placeholder");
        ReflectionTestUtils.setField(credentials, "templateId", "placeholder");
        ReflectionTestUtils.setField(credentials, "webhookSecret", "test-secret");

        // Envelope service is spied so tests can stub fetchEnvelopeStatusForPlayer
        // without hitting the real DocuSign API.
        envelopeService = Mockito.spy(new DocuSignEnvelopeService(credentials, tokenCache, playerRepository));
        docuSignService = new DocuSignService(envelopeService, playerService);
    }

    @Test
    void isConfigured_returnsFalse_whenPlaceholderValues() {
        assertFalse(credentials.isConfigured());
    }

    @Test
    void isConfigured_returnsTrue_whenAllValuesSet() {
        ReflectionTestUtils.setField(credentials, "integrationKey", "real-key-123");
        ReflectionTestUtils.setField(credentials, "userId", "real-user-456");
        ReflectionTestUtils.setField(credentials, "accountId", "real-account-789");
        ReflectionTestUtils.setField(credentials, "templateId", "real-template-abc");
        ReflectionTestUtils.setField(credentials, "rsaPrivateKeyBytes", new byte[]{1, 2, 3});

        assertTrue(credentials.isConfigured());
    }

    @Test
    void createEnvelopeAndGetSigningUrl_throwsWhenNotConfigured() {
        Player player = Player.builder().id(1L).firstName("Test").lastName("Player").build();

        assertThrows(IllegalStateException.class,
                () -> docuSignService.createEnvelopeAndGetSigningUrl(player, "http://localhost/callback"));
    }

    @Test
    void handleWebhook_rejectsMissingSecret() {
        ReflectionTestUtils.setField(credentials, "webhookSecret", "");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> docuSignService.handleWebhook("{}", "signature"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void handleWebhook_rejectsNullSecret() {
        ReflectionTestUtils.setField(credentials, "webhookSecret", null);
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
        ReflectionTestUtils.setField(credentials, "integrationKey", "real-key-123");
        ReflectionTestUtils.setField(credentials, "userId", "real-user-456");
        ReflectionTestUtils.setField(credentials, "accountId", "real-account-789");
        ReflectionTestUtils.setField(credentials, "templateId", "real-template-abc");
        ReflectionTestUtils.setField(credentials, "rsaPrivateKeyBytes", new byte[]{1, 2, 3});

        Player player = Player.builder().id(99L).firstName("Orphan").lastName("Player").build();
        // player.getUser() is null

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> docuSignService.createEnvelopeAndGetSigningUrl(player, "http://localhost/callback"));
        assertTrue(ex.getMessage().contains("no linked user"));
    }

    // ─── markWaiverSigned() ───

    @Test
    void markWaiverSigned_flipsToSigned() {
        Player player = Player.builder().id(7L).firstName("T").lastName("P")
                .waiverEnvelopeId("env-7").waiverStatus("SENT").build();
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.markWaiverSigned(player);

        assertEquals("SIGNED", player.getWaiverStatus());
        assertNotNull(player.getWaiverSignedAt());
        verify(playerRepository).save(player);
    }

    @Test
    void markWaiverSigned_idempotentWhenAlreadySigned() {
        LocalDateTime originalSignedAt = LocalDateTime.of(2025, 6, 1, 12, 0);
        Player player = Player.builder().id(8L).firstName("T").lastName("P")
                .waiverEnvelopeId("env-8").waiverStatus("SIGNED")
                .waiverSignedAt(originalSignedAt).build();

        docuSignService.markWaiverSigned(player);

        assertEquals("SIGNED", player.getWaiverStatus());
        assertEquals(originalSignedAt, player.getWaiverSignedAt());
        verify(playerRepository, never()).save(any());
    }

    @Test
    void markWaiverSigned_noOpWhenPlayerNull() {
        docuSignService.markWaiverSigned(null);
        verify(playerRepository, never()).save(any());
    }

    @Test
    void markWaiverSigned_flipsEvenWhenNoEnvelopeId() {
        // Trust the return event even if the SENT save never persisted the envelope id.
        Player player = Player.builder().id(9L).firstName("T").lastName("P")
                .waiverStatus("PENDING").build();
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.markWaiverSigned(player);

        assertEquals("SIGNED", player.getWaiverStatus());
        assertNotNull(player.getWaiverSignedAt());
        verify(playerRepository).save(player);
    }

    // ─── syncWaiverStatus() ───

    @Test
    void syncWaiverStatus_noOpWhenNoEnvelopeId() throws Exception {
        Player player = Player.builder().id(1L).firstName("T").lastName("P")
                .waiverStatus("PENDING").build();

        docuSignService.syncWaiverStatus(player);

        verify(playerRepository, never()).save(any());
        verify(envelopeService, never()).fetchEnvelopeStatusForPlayer(any());
    }

    @Test
    void syncWaiverStatus_noOpWhenAlreadySigned() throws Exception {
        LocalDateTime originalSignedAt = LocalDateTime.of(2025, 6, 1, 12, 0);
        Player player = Player.builder().id(1L).firstName("T").lastName("P")
                .waiverEnvelopeId("env-1").waiverStatus("SIGNED")
                .waiverSignedAt(originalSignedAt).build();

        docuSignService.syncWaiverStatus(player);

        assertEquals(originalSignedAt, player.getWaiverSignedAt());
        verify(playerRepository, never()).save(any());
        verify(envelopeService, never()).fetchEnvelopeStatusForPlayer(any());
    }

    @Test
    void syncWaiverStatus_noOpWhenNotConfigured() throws Exception {
        // Defaults are placeholders → isConfigured() = false
        Player player = Player.builder().id(1L).firstName("T").lastName("P")
                .waiverEnvelopeId("env-1").waiverStatus("SENT").build();

        docuSignService.syncWaiverStatus(player);

        verify(playerRepository, never()).save(any());
        verify(envelopeService, never()).fetchEnvelopeStatusForPlayer(any());
    }

    @Test
    void syncWaiverStatus_flipsToSignedWhenPlayerRecipientCompleted() throws Exception {
        configureDocuSignReal();
        Player player = Player.builder().id(42L).firstName("T").lastName("P")
                .waiverEnvelopeId("env-42").waiverStatus("SENT").build();

        // Envelope still "sent" (CCs pending) but the player's own recipient is done
        doReturn(new DocuSignEnvelopeService.EnvelopeStatusSnapshot("sent", "completed"))
                .when(envelopeService).fetchEnvelopeStatusForPlayer(player);
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.syncWaiverStatus(player);

        assertEquals("SIGNED", player.getWaiverStatus());
        assertNotNull(player.getWaiverSignedAt());
        verify(playerRepository).save(player);
    }

    @Test
    void syncWaiverStatus_flipsToSignedWhenEnvelopeCompleted() throws Exception {
        configureDocuSignReal();
        Player player = Player.builder().id(43L).firstName("T").lastName("P")
                .waiverEnvelopeId("env-43").waiverStatus("SENT").build();

        doReturn(new DocuSignEnvelopeService.EnvelopeStatusSnapshot("completed", null))
                .when(envelopeService).fetchEnvelopeStatusForPlayer(player);
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.syncWaiverStatus(player);

        assertEquals("SIGNED", player.getWaiverStatus());
        verify(playerRepository).save(player);
    }

    @Test
    void syncWaiverStatus_leavesStatusUnchangedWhileRecipientStillPending() throws Exception {
        configureDocuSignReal();
        Player player = Player.builder().id(44L).firstName("T").lastName("P")
                .waiverEnvelopeId("env-44").waiverStatus("SENT").build();

        doReturn(new DocuSignEnvelopeService.EnvelopeStatusSnapshot("sent", "sent"))
                .when(envelopeService).fetchEnvelopeStatusForPlayer(player);

        docuSignService.syncWaiverStatus(player);

        assertEquals("SENT", player.getWaiverStatus());
        assertNull(player.getWaiverSignedAt());
        verify(playerRepository, never()).save(any());
    }

    @Test
    void syncWaiverStatus_flipsToDeclined() throws Exception {
        configureDocuSignReal();
        Player player = Player.builder().id(45L).firstName("T").lastName("P")
                .waiverEnvelopeId("env-45").waiverStatus("SENT").build();

        doReturn(new DocuSignEnvelopeService.EnvelopeStatusSnapshot("declined", null))
                .when(envelopeService).fetchEnvelopeStatusForPlayer(player);
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.syncWaiverStatus(player);

        assertEquals("DECLINED", player.getWaiverStatus());
        assertNull(player.getWaiverSignedAt());
        verify(playerRepository).save(player);
    }

    @Test
    void syncWaiverStatus_swallowsFetchErrors() throws Exception {
        configureDocuSignReal();
        Player player = Player.builder().id(46L).firstName("T").lastName("P")
                .waiverEnvelopeId("env-46").waiverStatus("SENT").build();

        doThrow(new RuntimeException("DocuSign unreachable"))
                .when(envelopeService).fetchEnvelopeStatusForPlayer(player);

        assertDoesNotThrow(() -> docuSignService.syncWaiverStatus(player));
        assertEquals("SENT", player.getWaiverStatus());
        verify(playerRepository, never()).save(any());
    }

    // ─── handleWebhook — recipient-level detection ───

    @Test
    void handleWebhook_flipsToSignedFromRecipientStatusEvenIfEnvelopeNotCompleted() {
        // Envelope-level status is "sent" (CCs pending) but this player's signer is "completed".
        String envelopeId = "env-recip-1";
        String payload = "{\"event\":\"recipient-completed\",\"data\":{" +
                "\"envelopeId\":\"" + envelopeId + "\"," +
                "\"envelopeSummary\":{" +
                "\"status\":\"sent\"," +
                "\"recipients\":{\"signers\":[" +
                "{\"clientUserId\":\"50\",\"status\":\"completed\"}," +
                "{\"clientUserId\":\"other\",\"status\":\"sent\"}" +
                "]}}}}";
        String hmac = computeHmac(payload, "test-secret");

        Player player = Player.builder().id(50L).firstName("T").lastName("P")
                .waiverEnvelopeId(envelopeId).waiverStatus("SENT").build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenReturn(player);

        docuSignService.handleWebhook(payload, hmac);

        assertEquals("SIGNED", player.getWaiverStatus());
        assertNotNull(player.getWaiverSignedAt());
        verify(playerRepository).save(player);
    }

    @Test
    void handleWebhook_ignoresRecipientForDifferentPlayer() {
        // Signers present but none match this player's clientUserId → fall back to envelope status.
        String envelopeId = "env-recip-2";
        String payload = "{\"event\":\"recipient-completed\",\"data\":{" +
                "\"envelopeId\":\"" + envelopeId + "\"," +
                "\"envelopeSummary\":{" +
                "\"status\":\"sent\"," +
                "\"recipients\":{\"signers\":[" +
                "{\"clientUserId\":\"999\",\"status\":\"completed\"}" +
                "]}}}}";
        String hmac = computeHmac(payload, "test-secret");

        Player player = Player.builder().id(51L).firstName("T").lastName("P")
                .waiverEnvelopeId(envelopeId).waiverStatus("SENT").build();
        when(playerRepository.findByWaiverEnvelopeId(envelopeId)).thenReturn(Optional.of(player));

        docuSignService.handleWebhook(payload, hmac);

        // Envelope is still "sent" → no recognized terminal state → no save
        assertEquals("SENT", player.getWaiverStatus());
        verify(playerRepository, never()).save(any());
    }

    private void configureDocuSignReal() {
        ReflectionTestUtils.setField(credentials, "integrationKey", "real-key-123");
        ReflectionTestUtils.setField(credentials, "userId", "real-user-456");
        ReflectionTestUtils.setField(credentials, "accountId", "real-account-789");
        ReflectionTestUtils.setField(credentials, "templateId", "real-template-abc");
        ReflectionTestUtils.setField(credentials, "rsaPrivateKeyBytes", new byte[]{1, 2, 3});
    }

    // ─── getPlayerByEmail() ───

    @Test
    void getPlayerByEmail_delegatesToPlayerService() {
        Player player = Player.builder().id(10L).firstName("Test").lastName("Player").build();
        when(playerService.findByUserEmail("player@test.com")).thenReturn(player);

        Player result = docuSignService.getPlayerByEmail("player@test.com");

        assertEquals(player, result);
        verify(playerService).findByUserEmail("player@test.com");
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
