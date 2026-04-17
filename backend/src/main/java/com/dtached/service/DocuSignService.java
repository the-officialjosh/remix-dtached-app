package com.dtached.service;

import com.docusign.esign.api.EnvelopesApi;
import com.docusign.esign.client.ApiClient;
import com.docusign.esign.client.ApiException;
import com.docusign.esign.client.auth.OAuth;
import com.docusign.esign.model.*;
import com.dtached.model.Player;
import com.dtached.model.User;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.UserRepository;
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
    private final UserRepository userRepository;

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

            playerRepository.findByWaiverEnvelopeId(envelopeId).ifPresentOrElse(player -> {
                // Idempotency: skip if already processed
                if ("completed".equalsIgnoreCase(status) && "SIGNED".equals(player.getWaiverStatus())) {
                    log.info("DocuSign webhook: envelope {} already SIGNED, skipping", envelopeId);
                    return;
                }
                if ("declined".equalsIgnoreCase(status) && "DECLINED".equals(player.getWaiverStatus())) {
                    log.info("DocuSign webhook: envelope {} already DECLINED, skipping", envelopeId);
                    return;
                }
                if ("expired".equalsIgnoreCase(status) && "EXPIRED".equals(player.getWaiverStatus())) {
                    log.info("DocuSign webhook: envelope {} already EXPIRED, skipping", envelopeId);
                    return;
                }

                if ("completed".equalsIgnoreCase(status)) {
                    player.setWaiverStatus("SIGNED");
                    player.setWaiverSignedAt(LocalDateTime.now());
                    log.info("DocuSign waiver SIGNED for player {} (envelope {})",
                            player.getId(), envelopeId);
                } else if ("declined".equalsIgnoreCase(status)) {
                    player.setWaiverStatus("DECLINED");
                    log.info("DocuSign waiver DECLINED for player {} (envelope {})",
                            player.getId(), envelopeId);
                } else if ("voided".equalsIgnoreCase(status)) {
                    player.setWaiverStatus("VOIDED");
                    log.info("DocuSign waiver VOIDED for player {} (envelope {})",
                            player.getId(), envelopeId);
                } else if ("expired".equalsIgnoreCase(status)) {
                    player.setWaiverStatus("EXPIRED");
                    log.info("DocuSign waiver EXPIRED for player {} (envelope {})",
                            player.getId(), envelopeId);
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
     * Resolves User → Player so controllers never touch repositories directly.
     */
    public Player getPlayerByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));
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
