package com.dtached.registration.application.service;

import com.docusign.esign.api.EnvelopesApi;
import com.docusign.esign.client.ApiClient;
import com.docusign.esign.client.ApiException;
import com.docusign.esign.client.auth.OAuth;
import com.docusign.esign.model.*;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.player.application.service.PlayerService;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocuSignService {

    private final PlayerRepository playerRepository;
    private final PlayerService playerService;

    @Value("${docusign.integration-key:placeholder}")
    private String integrationKey;

    @Value("${docusign.user-id:placeholder}")
    private String userId;

    @Value("${docusign.account-id:placeholder}")
    private String accountId;

    @Value("${docusign.template-id:placeholder}")
    private String templateId;

    @Value("${docusign.rsa-private-key-base64:}")
    private String rsaPrivateKeyBase64;

    @Value("${docusign.base-url:https://demo.docusign.net/restapi}")
    private String baseUrl;

    @Value("${docusign.auth-server:account-d.docusign.com}")
    private String authServer;

    @Value("${docusign.webhook-secret:}")
    private String webhookSecret;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    private byte[] rsaPrivateKeyBytes;
    private String cachedAccessToken;
    private Instant tokenExpiry = Instant.EPOCH;

    @PostConstruct
    public void init() {
        if (rsaPrivateKeyBase64 != null && !rsaPrivateKeyBase64.isBlank()) {
            rsaPrivateKeyBytes = Base64.getDecoder().decode(rsaPrivateKeyBase64);
            log.info("DocuSign RSA private key loaded ({} bytes)", rsaPrivateKeyBytes.length);
        }
        log.info("DocuSign configured: {}", isConfigured());
    }

    public boolean isConfigured() {
        return integrationKey != null && !integrationKey.isBlank() && !integrationKey.contains("placeholder")
                && userId != null && !userId.isBlank() && !userId.contains("placeholder")
                && accountId != null && !accountId.isBlank() && !accountId.contains("placeholder")
                && templateId != null && !templateId.isBlank() && !templateId.contains("placeholder")
                && rsaPrivateKeyBytes != null && rsaPrivateKeyBytes.length > 0;
    }

    private String getAccessToken() throws ApiException, IOException {
        if (cachedAccessToken != null && Instant.now().isBefore(tokenExpiry.minusSeconds(300))) {
            return cachedAccessToken;
        }

        log.info("DocuSign requesting JWT token: authServer={}, integrationKey={}..., userId={}..., keyBytes={}",
                authServer,
                integrationKey.length() > 8 ? integrationKey.substring(0, 8) : integrationKey,
                userId.length() > 8 ? userId.substring(0, 8) : userId,
                rsaPrivateKeyBytes != null ? rsaPrivateKeyBytes.length : 0);

        // Verify the RSA key has proper PEM format
        String keyPreview = new String(rsaPrivateKeyBytes, StandardCharsets.UTF_8);
        if (!keyPreview.contains("BEGIN RSA PRIVATE KEY")) {
            log.error("DocuSign RSA key is missing PEM headers! First 30 chars: {}",
                    keyPreview.substring(0, Math.min(30, keyPreview.length())));
            throw new IllegalStateException("RSA private key must include -----BEGIN RSA PRIVATE KEY----- header");
        }

        try {
            ApiClient apiClient = new ApiClient(baseUrl);
            apiClient.setOAuthBasePath(authServer);

            List<String> scopes = List.of(OAuth.Scope_SIGNATURE, OAuth.Scope_IMPERSONATION);
            OAuth.OAuthToken oAuthToken = apiClient.requestJWTUserToken(
                    integrationKey, userId, scopes, rsaPrivateKeyBytes, 3600);

            cachedAccessToken = oAuthToken.getAccessToken();
            tokenExpiry = Instant.now().plusSeconds(oAuthToken.getExpiresIn());
            log.info("DocuSign access token obtained, expires in {}s", oAuthToken.getExpiresIn());
            return cachedAccessToken;
        } catch (ApiException e) {
            log.error("DocuSign JWT token request FAILED: status={}, body={}", e.getCode(), e.getResponseBody(), e);
            throw e;
        } catch (Exception e) {
            log.error("DocuSign JWT token request FAILED: {}", e.getMessage(), e);
            throw e;
        }
    }

    @Transactional
    public String createEnvelopeAndGetSigningUrl(Player player, String returnUrl)
            throws ApiException, IOException {
        if (!isConfigured()) {
            throw new IllegalStateException("DocuSign is not configured");
        }
        if (player.getUser() == null) {
            throw new IllegalStateException("Player has no linked user account");
        }

        String accessToken = getAccessToken();

        ApiClient apiClient = new ApiClient(baseUrl);
        apiClient.addDefaultHeader("Authorization", "Bearer " + accessToken);
        EnvelopesApi envelopesApi = new EnvelopesApi(apiClient);

        // Build envelope from template
        TemplateRole signer = new TemplateRole();
        signer.setEmail(player.getUser().getEmail());
        signer.setName(player.getFullName());
        signer.setRoleName("Player");
        signer.setClientUserId(player.getId().toString());

        // Pre-fill text tabs on the template so the printed-name and date fields
        // don't render blank on the signed document. We populate by both tab type
        // (FullName / DateSigned — DocuSign auto-fill types) and a set of common
        // text-tab labels ("Name", "FullName", "PrintName", "Date") so whichever
        // variant the template uses will resolve.
        String today = java.time.LocalDate.now().toString();
        String fullName = player.getFullName();

        Tabs tabs = new Tabs();
        tabs.setTextTabs(java.util.List.of(
                textTab("FullName", fullName),
                textTab("Name", fullName),
                textTab("PrintName", fullName),
                textTab("CompetitorName", fullName),
                textTab("Date", today)
        ));
        signer.setTabs(tabs);

        EnvelopeDefinition envelope = new EnvelopeDefinition();
        envelope.setTemplateId(templateId);
        envelope.setTemplateRoles(List.of(signer));
        envelope.setStatus("sent");

        EnvelopeSummary envelopeSummary = envelopesApi.createEnvelope(accountId, envelope);
        String envelopeId = envelopeSummary.getEnvelopeId();

        // Update player record
        player.setWaiverEnvelopeId(envelopeId);
        player.setWaiverStatus("SENT");
        playerRepository.save(player);

        // Get embedded signing URL
        RecipientViewRequest viewRequest = new RecipientViewRequest();
        viewRequest.setReturnUrl(returnUrl);
        viewRequest.setAuthenticationMethod("none");
        viewRequest.setEmail(player.getUser().getEmail());
        viewRequest.setUserName(player.getFullName());
        viewRequest.setClientUserId(player.getId().toString());

        ViewUrl viewUrl = envelopesApi.createRecipientView(accountId, envelopeId, viewRequest);

        log.info("DocuSign envelope {} created for player {} ({})",
                envelopeId, player.getId(), player.getFullName());
        return viewUrl.getUrl();
    }

    /**
     * Unconditionally flips the player's waiver record to SIGNED. Intended for
     * the frontend return-from-DocuSign flow: the embedded-signing redirect
     * with {@code event=signing_complete} is DocuSign-guaranteed, so we trust
     * it and don't round-trip through the REST API. Idempotent.
     */
    @Transactional
    public void markWaiverSigned(Player player) {
        if (player == null) return;
        if ("SIGNED".equals(player.getWaiverStatus())) return;
        player.setWaiverStatus("SIGNED");
        player.setWaiverSignedAt(LocalDateTime.now());
        playerRepository.save(player);
        log.info("Waiver confirmed SIGNED for player {} (envelope {})",
                player.getId(), player.getWaiverEnvelopeId());
    }

    /**
     * Actively pulls envelope + recipient status from DocuSign and flips the
     * player's waiver state based on the *player's own recipient* completing.
     *
     * Why this exists on top of the webhook: (a) webhook may fire after the user
     * returns to the app, and (b) webhook only reports envelope-level status,
     * so templates with additional signers/CCs never complete from the player's
     * perspective. We key on the recipient matched by clientUserId.
     */
    @Transactional
    public void syncWaiverStatus(Player player) {
        if (player == null || player.getWaiverEnvelopeId() == null || player.getWaiverEnvelopeId().isBlank()) {
            return;
        }
        String current = player.getWaiverStatus();
        if ("SIGNED".equals(current) || "DECLINED".equals(current)
                || "VOIDED".equals(current) || "EXPIRED".equals(current)) {
            return;
        }
        if (!isConfigured()) {
            return;
        }

        EnvelopeStatusSnapshot snapshot;
        try {
            snapshot = fetchEnvelopeStatusForPlayer(player);
        } catch (Exception e) {
            log.warn("DocuSign sync failed for player {} envelope {}: {}",
                    player.getId(), player.getWaiverEnvelopeId(), e.getMessage());
            return;
        }
        applySnapshot(player, snapshot);
    }

    /** Package-private so tests can spy-stub without hitting DocuSign. */
    EnvelopeStatusSnapshot fetchEnvelopeStatusForPlayer(Player player) throws ApiException, IOException {
        String accessToken = getAccessToken();
        ApiClient apiClient = new ApiClient(baseUrl);
        apiClient.addDefaultHeader("Authorization", "Bearer " + accessToken);
        EnvelopesApi envelopesApi = new EnvelopesApi(apiClient);

        String envelopeId = player.getWaiverEnvelopeId();
        Envelope envelope = envelopesApi.getEnvelope(accountId, envelopeId, null);
        Recipients recipients = envelopesApi.listRecipients(accountId, envelopeId);

        String recipientStatus = null;
        if (recipients != null && recipients.getSigners() != null) {
            String target = player.getId().toString();
            recipientStatus = recipients.getSigners().stream()
                    .filter(s -> target.equals(s.getClientUserId()))
                    .map(Signer::getStatus)
                    .findFirst()
                    .orElse(null);
        }
        return new EnvelopeStatusSnapshot(envelope != null ? envelope.getStatus() : null, recipientStatus);
    }

    private void applySnapshot(Player player, EnvelopeStatusSnapshot snapshot) {
        String env = snapshot.envelopeStatus();
        String recip = snapshot.recipientStatus();

        if ("completed".equalsIgnoreCase(recip) || "completed".equalsIgnoreCase(env)) {
            player.setWaiverStatus("SIGNED");
            player.setWaiverSignedAt(LocalDateTime.now());
            playerRepository.save(player);
            log.info("DocuSign sync: waiver SIGNED for player {} (envelope {}, recipient={}, envStatus={})",
                    player.getId(), player.getWaiverEnvelopeId(), recip, env);
            return;
        }
        if ("declined".equalsIgnoreCase(recip) || "declined".equalsIgnoreCase(env)) {
            player.setWaiverStatus("DECLINED");
            playerRepository.save(player);
            log.info("DocuSign sync: waiver DECLINED for player {} (envelope {})",
                    player.getId(), player.getWaiverEnvelopeId());
            return;
        }
        if ("voided".equalsIgnoreCase(env)) {
            player.setWaiverStatus("VOIDED");
            playerRepository.save(player);
            return;
        }
        if ("expired".equalsIgnoreCase(env)) {
            player.setWaiverStatus("EXPIRED");
            playerRepository.save(player);
        }
    }

    public record EnvelopeStatusSnapshot(String envelopeStatus, String recipientStatus) {}

    @Transactional
    public void handleWebhook(String payload, String hmacHeader) {
        // Always require webhook secret — reject if not configured
        if (webhookSecret == null || webhookSecret.isBlank()) {
            log.warn("DocuSign webhook rejected: secret not configured");
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Webhook secret not configured");
        }

        // Verify HMAC signature using constant-time comparison to prevent timing attacks
        String computed = computeHmac(payload, webhookSecret);
        byte[] computedBytes = Base64.getDecoder().decode(computed);
        byte[] headerBytes = Base64.getDecoder().decode(hmacHeader);
        if (!MessageDigest.isEqual(computedBytes, headerBytes)) {
            log.warn("DocuSign webhook rejected: invalid signature");
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid webhook signature");
        }

        // Parse the JSON payload (REST v2.1 format)
        // Structure: { event, data: { envelopeId, envelopeSummary: { status } } }
        try {
            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var root = mapper.readTree(payload);
            var data = root.path("data");
            String envelopeId = data.path("envelopeId").asText(null);
            String status = data.path("envelopeSummary").path("status").asText(null);

            if (envelopeId == null || envelopeId.isBlank()) {
                log.warn("DocuSign webhook: missing envelopeId");
                return;
            }

            JsonNode recipientsNode = data.path("envelopeSummary").path("recipients");

            playerRepository.findByWaiverEnvelopeId(envelopeId).ifPresentOrElse(player -> {
                // Templates with CCs or additional signers never go to envelope-level
                // "completed" for this player. When the payload includes recipients[],
                // prefer THIS player's recipient status (matched by clientUserId).
                String recipientStatus = findPlayerRecipientStatus(recipientsNode, player);
                String effectiveStatus = recipientStatus != null ? recipientStatus : status;

                // Idempotency: skip if already processed
                if ("completed".equalsIgnoreCase(effectiveStatus) && "SIGNED".equals(player.getWaiverStatus())) {
                    log.info("DocuSign webhook: envelope {} already SIGNED, skipping", envelopeId);
                    return;
                }
                if ("declined".equalsIgnoreCase(effectiveStatus) && "DECLINED".equals(player.getWaiverStatus())) {
                    log.info("DocuSign webhook: envelope {} already DECLINED, skipping", envelopeId);
                    return;
                }
                if ("expired".equalsIgnoreCase(effectiveStatus) && "EXPIRED".equals(player.getWaiverStatus())) {
                    log.info("DocuSign webhook: envelope {} already EXPIRED, skipping", envelopeId);
                    return;
                }

                if ("completed".equalsIgnoreCase(effectiveStatus)) {
                    player.setWaiverStatus("SIGNED");
                    player.setWaiverSignedAt(LocalDateTime.now());
                    log.info("DocuSign waiver SIGNED for player {} (envelope {}, recipient match={})",
                            player.getId(), envelopeId, recipientStatus != null);
                } else if ("declined".equalsIgnoreCase(effectiveStatus)) {
                    player.setWaiverStatus("DECLINED");
                    log.info("DocuSign waiver DECLINED for player {} (envelope {})",
                            player.getId(), envelopeId);
                } else if ("voided".equalsIgnoreCase(effectiveStatus)) {
                    player.setWaiverStatus("VOIDED");
                    log.info("DocuSign waiver VOIDED for player {} (envelope {})",
                            player.getId(), envelopeId);
                } else if ("expired".equalsIgnoreCase(effectiveStatus)) {
                    player.setWaiverStatus("EXPIRED");
                    log.info("DocuSign waiver EXPIRED for player {} (envelope {})",
                            player.getId(), envelopeId);
                } else {
                    return; // unknown / intermediate status — do not save
                }
                playerRepository.save(player);
            }, () -> log.warn("DocuSign webhook: no player found for envelope {}", envelopeId));

        } catch (Exception e) {
            log.error("Failed to process DocuSign webhook: {}", e.getMessage());
            throw new RuntimeException("Failed to process DocuSign webhook", e);
        }
    }

    /**
     * Looks up a Player by the authenticated user's email address.
     * Delegates to PlayerService.findByUserEmail to avoid duplicate lookup logic.
     */
    public Player getPlayerByEmail(String email) {
        return playerService.findByUserEmail(email);
    }

    private Text textTab(String label, String value) {
        Text t = new Text();
        t.setTabLabel(label);
        t.setValue(value);
        return t;
    }

    /**
     * Given a Connect payload's {@code envelopeSummary.recipients} node, returns
     * the status of the signer whose {@code clientUserId} matches the player's id.
     * Returns {@code null} if the node or a matching signer isn't present.
     */
    private String findPlayerRecipientStatus(JsonNode recipients, Player player) {
        if (recipients == null || recipients.isMissingNode() || player == null || player.getId() == null) {
            return null;
        }
        String target = player.getId().toString();
        JsonNode signers = recipients.path("signers");
        if (!signers.isArray()) {
            return null;
        }
        for (JsonNode signer : signers) {
            String clientUserId = signer.path("clientUserId").asText(null);
            if (target.equals(clientUserId)) {
                String signerStatus = signer.path("status").asText(null);
                return signerStatus != null && !signerStatus.isBlank() ? signerStatus : null;
            }
        }
        return null;
    }

    private String computeHmac(String payload, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("HMAC computation failed", e);
        }
    }
}
