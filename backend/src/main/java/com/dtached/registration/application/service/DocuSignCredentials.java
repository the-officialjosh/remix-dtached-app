package com.dtached.registration.application.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Base64;

/**
 * Holds all DocuSign configuration: integration key, user id, account id,
 * template id, auth server, base URL, webhook HMAC secret, and the RSA
 * private key bytes used to mint JWTs.
 *
 * <p>Exposes credential material to the other two collaborators
 * ({@link DocuSignTokenCache}, {@link DocuSignEnvelopeService}) via getters
 * but never logs the RSA key bytes, the HMAC secret, or anything else
 * secret-equivalent. The {@code integrationKey}/{@code userId} are OAuth
 * client identifiers (not secrets) so logging a short prefix for operational
 * diagnostics is acceptable.
 */
@Service
@Slf4j
public class DocuSignCredentials {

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

    private byte[] rsaPrivateKeyBytes;

    @PostConstruct
    public void init() {
        if (rsaPrivateKeyBase64 != null && !rsaPrivateKeyBase64.isBlank()) {
            rsaPrivateKeyBytes = Base64.getDecoder().decode(rsaPrivateKeyBase64);
            log.info("DocuSign RSA private key loaded ({} bytes)", rsaPrivateKeyBytes.length);
        }
        log.info("DocuSign configured: {}", isConfigured());
    }

    /**
     * Returns true when every required credential is present and non-placeholder,
     * including the RSA private key bytes required for JWT minting.
     */
    public boolean isConfigured() {
        return integrationKey != null && !integrationKey.isBlank() && !integrationKey.contains("placeholder")
                && userId != null && !userId.isBlank() && !userId.contains("placeholder")
                && accountId != null && !accountId.isBlank() && !accountId.contains("placeholder")
                && templateId != null && !templateId.isBlank() && !templateId.contains("placeholder")
                && rsaPrivateKeyBytes != null && rsaPrivateKeyBytes.length > 0;
    }

    public String getIntegrationKey() {
        return integrationKey;
    }

    public String getUserId() {
        return userId;
    }

    public String getAccountId() {
        return accountId;
    }

    public String getTemplateId() {
        return templateId;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public String getAuthServer() {
        return authServer;
    }

    public String getWebhookSecret() {
        return webhookSecret;
    }

    public byte[] getRsaPrivateKeyBytes() {
        return rsaPrivateKeyBytes;
    }
}
