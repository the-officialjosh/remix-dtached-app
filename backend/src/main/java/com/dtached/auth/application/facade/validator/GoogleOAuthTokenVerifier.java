package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.OAuthProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Verifies Google ID tokens via Google's tokeninfo endpoint.
 *
 * <p>Equivalent behaviour to the legacy {@code OAuthService.verifyGoogleToken}
 * — this is deliberately a mechanical extract so existing flows keep
 * working bit-for-bit. Extending to APPLE/FACEBOOK providers later means
 * either switching on {@code provider} here or introducing per-provider
 * beans and a composite.
 */
@Component
@Slf4j
public class GoogleOAuthTokenVerifier implements OAuthTokenVerifier {

    private static final String GOOGLE_TOKEN_INFO_URL = "https://oauth2.googleapis.com/tokeninfo?id_token=";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

    private final ObjectMapper objectMapper;
    private final String googleClientId;
    private final HttpClient httpClient;

    @Autowired
    public GoogleOAuthTokenVerifier(
            ObjectMapper objectMapper,
            @Value("${app.oauth.google.client-id:}") String googleClientId
    ) {
        this(objectMapper, googleClientId, HttpClient.newBuilder()
                .connectTimeout(REQUEST_TIMEOUT)
                .build());
    }

    // Visible for testing — inject a stub HttpClient.
    GoogleOAuthTokenVerifier(ObjectMapper objectMapper, String googleClientId, HttpClient httpClient) {
        this.objectMapper = objectMapper;
        this.googleClientId = googleClientId;
        this.httpClient = httpClient;
    }

    @Override
    public JsonNode verify(OAuthProvider provider, String idToken) {
        if (provider != OAuthProvider.GOOGLE) {
            throw new IllegalStateException("Provider not supported: " + provider);
        }
        if (googleClientId == null || googleClientId.isBlank()) {
            throw new IllegalStateException("Google OAuth is not configured");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new BadCredentialsException("Missing Google id token");
        }

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_TOKEN_INFO_URL + idToken))
                    .timeout(REQUEST_TIMEOUT)
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new BadCredentialsException("Invalid Google token");
            }

            JsonNode payload = objectMapper.readTree(response.body());
            String aud = payload.has("aud") ? payload.get("aud").asText() : "";
            if (!googleClientId.equals(aud)) {
                throw new BadCredentialsException("Google token was not issued for this application");
            }
            return payload;
        } catch (BadCredentialsException | IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            log.error("Failed to verify Google token", e);
            throw new BadCredentialsException("Failed to verify Google token");
        }
    }
}
