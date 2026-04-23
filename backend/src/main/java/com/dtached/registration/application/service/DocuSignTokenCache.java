package com.dtached.registration.application.service;

import com.docusign.esign.client.ApiClient;
import com.docusign.esign.client.ApiException;
import com.docusign.esign.client.auth.OAuth;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

/**
 * Mints and caches DocuSign OAuth access tokens obtained via the JWT user
 * consent flow. Uses an in-memory cache with a 5-minute safety buffer before
 * expiry.
 *
 * <p>Never logs the access token itself — only the expiry window and the
 * OAuth client identifier prefixes (integration key / user id), which are not
 * considered secrets.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DocuSignTokenCache {

    private final DocuSignCredentials credentials;

    private String cachedAccessToken;
    private Instant tokenExpiry = Instant.EPOCH;

    /**
     * Returns a valid access token, minting a fresh one (and updating the
     * cache) if the current token is within 5 minutes of expiry.
     */
    public String getAccessToken() throws ApiException, IOException {
        if (cachedAccessToken != null && Instant.now().isBefore(tokenExpiry.minusSeconds(300))) {
            return cachedAccessToken;
        }

        String integrationKey = credentials.getIntegrationKey();
        String userId = credentials.getUserId();
        byte[] rsaPrivateKeyBytes = credentials.getRsaPrivateKeyBytes();

        log.info("DocuSign requesting JWT token: authServer={}, integrationKey={}..., userId={}..., keyBytes={}",
                credentials.getAuthServer(),
                integrationKey != null && integrationKey.length() > 8 ? integrationKey.substring(0, 8) : integrationKey,
                userId != null && userId.length() > 8 ? userId.substring(0, 8) : userId,
                rsaPrivateKeyBytes != null ? rsaPrivateKeyBytes.length : 0);

        // Verify the RSA key has proper PEM format. We check the decoded key
        // bytes for the PEM header marker but never log the key content itself:
        // even a short prefix could leak private-key material on a malformed
        // key that's missing the header.
        if (rsaPrivateKeyBytes == null || rsaPrivateKeyBytes.length == 0) {
            log.error("DocuSign RSA key is not loaded — cannot mint JWT");
            throw new IllegalStateException("RSA private key must include -----BEGIN RSA PRIVATE KEY----- header");
        }
        String keyPreview = new String(rsaPrivateKeyBytes, StandardCharsets.UTF_8);
        if (!keyPreview.contains("BEGIN RSA PRIVATE KEY")) {
            log.error("DocuSign RSA key is missing PEM headers (length={} bytes)", rsaPrivateKeyBytes.length);
            throw new IllegalStateException("RSA private key must include -----BEGIN RSA PRIVATE KEY----- header");
        }

        try {
            ApiClient apiClient = new ApiClient(credentials.getBaseUrl());
            apiClient.setOAuthBasePath(credentials.getAuthServer());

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
}
