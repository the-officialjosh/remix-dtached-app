package com.dtached.registration.application.service;

import com.docusign.esign.api.EnvelopesApi;
import com.docusign.esign.client.ApiClient;
import com.docusign.esign.client.ApiException;
import com.docusign.esign.model.Envelope;
import com.docusign.esign.model.EnvelopeDefinition;
import com.docusign.esign.model.EnvelopeSummary;
import com.docusign.esign.model.RecipientViewRequest;
import com.docusign.esign.model.Recipients;
import com.docusign.esign.model.Signer;
import com.docusign.esign.model.Tabs;
import com.docusign.esign.model.TemplateRole;
import com.docusign.esign.model.Text;
import com.docusign.esign.model.ViewUrl;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

/**
 * DocuSign envelope lifecycle operations: envelope creation, embedded
 * signing URL generation, webhook HMAC validation + processing, and
 * envelope/recipient status sync.
 *
 * <p>Depends on {@link DocuSignCredentials} (for account id / template id /
 * webhook secret / base url) and {@link DocuSignTokenCache} (for OAuth
 * access tokens).
 *
 * <p>Never logs the HMAC webhook secret or the raw OAuth token. The
 * constant-time {@link MessageDigest#isEqual} comparison is preserved to
 * defend against timing attacks.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DocuSignEnvelopeService {

    private final DocuSignCredentials credentials;
    private final DocuSignTokenCache tokenCache;
    private final PlayerRepository playerRepository;

    @Transactional
    public String createEnvelopeAndGetSigningUrl(Player player, String returnUrl)
            throws ApiException, IOException {
        if (!credentials.isConfigured()) {
            throw new IllegalStateException("DocuSign is not configured");
        }
        if (player.getUser() == null) {
            throw new IllegalStateException("Player has no linked user account");
        }

        String accessToken = tokenCache.getAccessToken();

        ApiClient apiClient = new ApiClient(credentials.getBaseUrl());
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
        envelope.setTemplateId(credentials.getTemplateId());
        envelope.setTemplateRoles(List.of(signer));
        envelope.setStatus("sent");

        EnvelopeSummary envelopeSummary = envelopesApi.createEnvelope(credentials.getAccountId(), envelope);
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

        ViewUrl viewUrl = envelopesApi.createRecipientView(credentials.getAccountId(), envelopeId, viewRequest);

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
        if (!credentials.isConfigured()) {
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
        String accessToken = tokenCache.getAccessToken();
        ApiClient apiClient = new ApiClient(credentials.getBaseUrl());
        apiClient.addDefaultHeader("Authorization", "Bearer " + accessToken);
        EnvelopesApi envelopesApi = new EnvelopesApi(apiClient);

        String accountId = credentials.getAccountId();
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
        String webhookSecret = credentials.getWebhookSecret();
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
