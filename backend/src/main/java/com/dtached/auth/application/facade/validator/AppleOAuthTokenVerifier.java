package com.dtached.auth.application.facade.validator;

import com.auth0.jwk.JwkProvider;
import com.auth0.jwk.JwkProviderBuilder;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.Claim;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.dtached.auth.application.facade.OAuthProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Verifies Apple Sign-In credentials by exchanging an authorization code for tokens
 * at Apple's {@code /auth/token} endpoint and verifying the resulting id_token.
 *
 * <p>For {@link OAuthProvider#APPLE}, the {@code token} argument to {@code verify(...)}
 * is Apple's authorization code, NOT an id_token. The authorization code is exchanged
 * for an id_token via Apple's {@code /auth/token} endpoint; only the resulting id_token
 * is subject to JWKS verification.
 *
 * <p>Exception contract:
 * <ul>
 *   <li>{@link BadCredentialsException} — token/code is wrong, expired, or for another app.</li>
 *   <li>{@link IllegalStateException}   — Apple OAuth is not configured, or Apple is unreachable.</li>
 * </ul>
 *
 * <p>The returned {@link JsonNode} always contains {@code email}, {@code sub},
 * {@code email_verified}, {@code given_name} (null), and {@code family_name} (null).
 * Names are not embedded in Apple's id_token; they are handled by the
 * {@code OAuthCredential} path in T4.
 */
@Component
@Slf4j
public class AppleOAuthTokenVerifier implements OAuthTokenVerifier {

    private static final String APPLE_TOKEN_URL = "https://appleid.apple.com/auth/token";
    private static final String APPLE_ISSUER    = "https://appleid.apple.com";
    private static final String APPLE_JWKS_URL  = "https://appleid.apple.com/auth/keys";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

    private final AppleClientSecretGenerator appleClientSecretGenerator;
    private final ObjectMapper objectMapper;
    private final String clientId;
    private final String redirectUri;
    private final HttpClient http;
    private final JwkProvider jwksProvider;

    @Autowired
    public AppleOAuthTokenVerifier(
            AppleClientSecretGenerator appleClientSecretGenerator,
            ObjectMapper objectMapper,
            @Value("${app.oauth.apple.client-id:}") String clientId,
            @Value("${app.oauth.apple.redirect-uri:}") String redirectUri
    ) {
        this(
                appleClientSecretGenerator,
                objectMapper,
                clientId,
                redirectUri,
                HttpClient.newBuilder().connectTimeout(REQUEST_TIMEOUT).build(),
                new JwkProviderBuilder(APPLE_JWKS_URL)
                        .cached(10, 1, TimeUnit.HOURS)
                        .rateLimited(10, 1, TimeUnit.MINUTES)
                        .build()
        );
    }

    // package-private test constructor — allows injecting stub HttpClient and JwkProvider
    AppleOAuthTokenVerifier(
            AppleClientSecretGenerator secretGen,
            String clientId,
            String redirectUri,
            HttpClient http,
            JwkProvider jwksProvider
    ) {
        this(secretGen, new ObjectMapper(), clientId, redirectUri, http, jwksProvider);
    }

    // canonical constructor
    private AppleOAuthTokenVerifier(
            AppleClientSecretGenerator secretGen,
            ObjectMapper objectMapper,
            String clientId,
            String redirectUri,
            HttpClient http,
            JwkProvider jwksProvider
    ) {
        this.appleClientSecretGenerator = secretGen;
        this.objectMapper   = objectMapper;
        this.clientId       = clientId;
        this.redirectUri    = redirectUri;
        this.http           = http;
        this.jwksProvider   = jwksProvider;
    }

    @Override
    public JsonNode verify(OAuthProvider provider, String token) {
        if (provider != OAuthProvider.APPLE) {
            throw new IllegalStateException("Provider not supported: " + provider);
        }
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalStateException("Apple OAuth not configured");
        }

        // Step 1: exchange the authorization code for tokens at Apple's /auth/token endpoint
        JsonNode tokenResponse = exchangeAuthorizationCode(token);

        // Step 2: extract and verify the id_token from the response
        String idToken = tokenResponse.path("id_token").asText(null);
        if (idToken == null || idToken.isBlank()) {
            throw new BadCredentialsException("Apple token exchange failed");
        }

        DecodedJWT decoded = verifyIdToken(idToken);

        // Step 3: assemble the normalized JsonNode payload
        return buildPayload(decoded);
    }

    // ── private: authorization-code exchange ─────────────────────────────────

    private JsonNode exchangeAuthorizationCode(String authorizationCode) {
        String clientSecret = appleClientSecretGenerator.generate();
        String formBody = buildFormBody(authorizationCode, clientSecret);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(APPLE_TOKEN_URL))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formBody))
                .build();

        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            log.warn("Apple token exchange timed out");
            throw new IllegalStateException("Apple upstream unavailable");
        } catch (ConnectException e) {
            log.warn("Apple token exchange connection refused");
            throw new IllegalStateException("Apple upstream unavailable");
        } catch (IOException | InterruptedException e) {
            log.warn("Apple token exchange I/O error: {}", e.getClass().getSimpleName());
            throw new IllegalStateException("Apple upstream unavailable");
        }

        int status = response.statusCode();
        if (status >= 400 && status < 500) {
            // Log only the Apple error field, never the raw body or the auth code
            String appleError = extractAppleError(response.body());
            log.warn("Apple token exchange failed with HTTP {}: error={}", status, appleError);
            throw new BadCredentialsException("Apple token exchange failed");
        }
        if (status >= 500) {
            log.warn("Apple token endpoint returned server error HTTP {}", status);
            throw new IllegalStateException("Apple upstream unavailable");
        }

        try {
            return objectMapper.readTree(response.body());
        } catch (Exception e) {
            log.warn("Failed to parse Apple token response JSON");
            throw new IllegalStateException("Apple upstream unavailable");
        }
    }

    private String buildFormBody(String authorizationCode, String clientSecret) {
        return "client_id=" + encode(clientId)
             + "&client_secret=" + encode(clientSecret)
             + "&code=" + encode(authorizationCode)
             + "&grant_type=authorization_code"
             + "&redirect_uri=" + encode(redirectUri);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /**
     * Extracts only the {@code error} field from Apple's JSON error body.
     * Never returns the full body — prevents raw body or sensitive values from appearing in logs.
     */
    private String extractAppleError(String body) {
        try {
            JsonNode node = objectMapper.readTree(body);
            JsonNode errorNode = node.get("error");
            return (errorNode != null && !errorNode.isNull()) ? errorNode.asText() : "unknown";
        } catch (Exception e) {
            return "unknown";
        }
    }

    // ── private: id_token JWKS verification ─────────────────────────────────

    private DecodedJWT verifyIdToken(String idToken) {
        DecodedJWT unverified = JWT.decode(idToken);
        String kid = unverified.getKeyId();

        RSAPublicKey publicKey;
        try {
            publicKey = (RSAPublicKey) jwksProvider.get(kid).getPublicKey();
        } catch (Exception e) {
            log.warn("Failed to fetch Apple JWKS key (kid={}): {}", kid, e.getClass().getSimpleName());
            throw new IllegalStateException("Apple JWKS fetch failed");
        }

        try {
            return JWT.require(Algorithm.RSA256(publicKey, null))
                    .withIssuer(APPLE_ISSUER)
                    .withAudience(clientId)
                    .build()
                    .verify(idToken);
        } catch (Exception e) {
            // Never log the idToken itself
            log.warn("Apple id_token verification failed: {}", e.getMessage());
            throw new BadCredentialsException("Apple id_token invalid");
        }
    }

    // ── private: payload assembly ────────────────────────────────────────────

    private JsonNode buildPayload(DecodedJWT decoded) {
        ObjectNode node = objectMapper.createObjectNode();
        node.put("email",          decoded.getClaim("email").asString());
        node.put("sub",            decoded.getSubject());
        node.put("email_verified", parseEmailVerified(decoded.getClaim("email_verified")));
        node.putNull("given_name");
        node.putNull("family_name");
        return node;
    }

    private static boolean parseEmailVerified(Claim claim) {
        if (claim.isNull() || claim.isMissing()) return false;
        Boolean b = claim.asBoolean();
        if (b != null) return b;
        String s = claim.asString();
        return "true".equalsIgnoreCase(s);
    }
}
