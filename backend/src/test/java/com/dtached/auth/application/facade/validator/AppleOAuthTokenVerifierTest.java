package com.dtached.auth.application.facade.validator;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.auth0.jwk.Jwk;
import com.auth0.jwk.JwkProvider;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.dtached.auth.application.facade.OAuthProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AppleOAuthTokenVerifierTest {

    private static final String CLIENT_ID    = "com.example.dtached";
    private static final String REDIRECT_URI = "https://example.com/callback";
    private static final String KID          = "test-key-id-001";
    private static final String APPLE_ISS    = "https://appleid.apple.com";

    private static RSAPublicKey  rsaPublic;
    private static RSAPrivateKey rsaPrivate;
    private static RSAPublicKey  wrongRsaPublic;
    private static RSAPrivateKey wrongRsaPrivate;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @BeforeAll
    static void generateKeys() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);

        KeyPair main  = kpg.generateKeyPair();
        rsaPublic  = (RSAPublicKey)  main.getPublic();
        rsaPrivate = (RSAPrivateKey) main.getPrivate();

        KeyPair other = kpg.generateKeyPair();
        wrongRsaPublic  = (RSAPublicKey)  other.getPublic();
        wrongRsaPrivate = (RSAPrivateKey) other.getPrivate();
    }

    // ── helpers ─────────────────────────────────────────────────────────────────

    /** Build a valid, signed Apple id_token. */
    private static String validIdToken(String email, boolean emailVerified) {
        return JWT.create()
                .withKeyId(KID)
                .withIssuer(APPLE_ISS)
                .withAudience(CLIENT_ID)
                .withSubject("apple.user.sub.123")
                .withClaim("email", email)
                .withClaim("email_verified", emailVerified)
                .withExpiresAt(Date.from(Instant.now().plusSeconds(3600)))
                .sign(Algorithm.RSA256(rsaPublic, rsaPrivate));
    }

    /** Build an id_token where email_verified is a STRING (Apple can send it either way). */
    private static String idTokenWithStringEmailVerified(String emailVerifiedValue) {
        return JWT.create()
                .withKeyId(KID)
                .withIssuer(APPLE_ISS)
                .withAudience(CLIENT_ID)
                .withSubject("apple.user.sub.123")
                .withClaim("email", "user@example.com")
                .withClaim("email_verified", emailVerifiedValue)
                .withExpiresAt(Date.from(Instant.now().plusSeconds(3600)))
                .sign(Algorithm.RSA256(rsaPublic, rsaPrivate));
    }

    /** Build a JwkProvider mock that resolves KID → our test RSA public key. */
    private static JwkProvider jwkProviderForMainKey() throws Exception {
        Jwk jwk = mock(Jwk.class);
        when(jwk.getPublicKey()).thenReturn(rsaPublic);
        JwkProvider provider = mock(JwkProvider.class);
        when(provider.get(KID)).thenReturn(jwk);
        return provider;
    }

    /** Build an AppleOAuthTokenVerifier with a stubbed HttpClient and JwkProvider. */
    private static AppleOAuthTokenVerifier verifier(HttpClient http, JwkProvider jwks) {
        AppleClientSecretGenerator secretGen = mock(AppleClientSecretGenerator.class);
        when(secretGen.generate()).thenReturn("dummy-client-secret");
        return new AppleOAuthTokenVerifier(secretGen, CLIENT_ID, REDIRECT_URI, http, jwks);
    }

    /** Build a mock HttpClient that returns a 200 response with the given body. */
    @SuppressWarnings("unchecked")
    private static HttpClient httpReturning200(String body) throws Exception {
        HttpClient http = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(200);
        when(response.body()).thenReturn(body);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(response);
        return http;
    }

    /** Build a mock HttpClient that returns a specific status code. */
    @SuppressWarnings("unchecked")
    private static HttpClient httpReturningStatus(int status) throws Exception {
        HttpClient http = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn("{\"error\":\"invalid_client\"}");
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(response);
        return http;
    }

    /** Build a mock HttpClient that throws the given exception on send(). */
    @SuppressWarnings("unchecked")
    private static HttpClient httpThrowing(Exception ex) throws Exception {
        HttpClient http = mock(HttpClient.class);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(ex);
        return http;
    }

    // ── tests ────────────────────────────────────────────────────────────────────

    @Test
    void supports_onlyApple() {
        AppleOAuthTokenVerifier v = verifier(mock(HttpClient.class), mock(JwkProvider.class));
        assertTrue(v.supports(OAuthProvider.APPLE));
        assertFalse(v.supports(OAuthProvider.GOOGLE));
    }

    @Test
    void happyPath_returnsCorrectJsonNode() throws Exception {
        String idToken = validIdToken("player@example.com", true);
        String responseBody = MAPPER.writeValueAsString(
                MAPPER.createObjectNode()
                      .put("id_token", idToken)
                      .put("refresh_token", "refresh-x"));

        AppleOAuthTokenVerifier v = verifier(httpReturning200(responseBody), jwkProviderForMainKey());
        JsonNode result = v.verify(OAuthProvider.APPLE, "auth-code-abc");

        assertThat(result.get("email").asText()).isEqualTo("player@example.com");
        assertThat(result.get("sub").asText()).isEqualTo("apple.user.sub.123");
        assertThat(result.get("email_verified").asBoolean()).isTrue();
        assertThat(result.get("given_name").isNull()).isTrue();
        assertThat(result.get("family_name").isNull()).isTrue();
    }

    @Test
    void wrongSigningKey_throwsBadCredentials() throws Exception {
        // id_token signed with a DIFFERENT key than what JwkProvider returns
        String idToken = JWT.create()
                .withKeyId(KID)
                .withIssuer(APPLE_ISS)
                .withAudience(CLIENT_ID)
                .withSubject("sub")
                .withClaim("email", "x@x.com")
                .withExpiresAt(Date.from(Instant.now().plusSeconds(3600)))
                .sign(Algorithm.RSA256(wrongRsaPublic, wrongRsaPrivate));  // signed with WRONG key

        String body = MAPPER.writeValueAsString(
                MAPPER.createObjectNode().put("id_token", idToken));

        // JwkProvider returns our MAIN public key → verification will fail
        AppleOAuthTokenVerifier v = verifier(httpReturning200(body), jwkProviderForMainKey());

        assertThatThrownBy(() -> v.verify(OAuthProvider.APPLE, "code"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("Apple id_token invalid");
    }

    @Test
    void wrongAud_throwsBadCredentials() throws Exception {
        String idToken = JWT.create()
                .withKeyId(KID)
                .withIssuer(APPLE_ISS)
                .withAudience("com.other.app")   // wrong audience
                .withSubject("sub")
                .withClaim("email", "x@x.com")
                .withExpiresAt(Date.from(Instant.now().plusSeconds(3600)))
                .sign(Algorithm.RSA256(rsaPublic, rsaPrivate));

        String body = MAPPER.writeValueAsString(
                MAPPER.createObjectNode().put("id_token", idToken));

        AppleOAuthTokenVerifier v = verifier(httpReturning200(body), jwkProviderForMainKey());

        assertThatThrownBy(() -> v.verify(OAuthProvider.APPLE, "code"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("Apple id_token invalid");
    }

    @Test
    void expiredIdToken_throwsBadCredentials() throws Exception {
        String idToken = JWT.create()
                .withKeyId(KID)
                .withIssuer(APPLE_ISS)
                .withAudience(CLIENT_ID)
                .withSubject("sub")
                .withClaim("email", "x@x.com")
                .withExpiresAt(Date.from(Instant.now().minusSeconds(60)))  // already expired
                .sign(Algorithm.RSA256(rsaPublic, rsaPrivate));

        String body = MAPPER.writeValueAsString(
                MAPPER.createObjectNode().put("id_token", idToken));

        AppleOAuthTokenVerifier v = verifier(httpReturning200(body), jwkProviderForMainKey());

        assertThatThrownBy(() -> v.verify(OAuthProvider.APPLE, "code"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("Apple id_token invalid");
    }

    @Test
    void emailVerifiedStringTrue_coercedToTrue() throws Exception {
        String idToken = idTokenWithStringEmailVerified("true");
        String body = MAPPER.writeValueAsString(
                MAPPER.createObjectNode().put("id_token", idToken));

        AppleOAuthTokenVerifier v = verifier(httpReturning200(body), jwkProviderForMainKey());
        JsonNode result = v.verify(OAuthProvider.APPLE, "code");

        assertThat(result.get("email_verified").asBoolean()).isTrue();
    }

    @Test
    void emailVerifiedStringFalse_coercedToFalse() throws Exception {
        String idToken = idTokenWithStringEmailVerified("false");
        String body = MAPPER.writeValueAsString(
                MAPPER.createObjectNode().put("id_token", idToken));

        AppleOAuthTokenVerifier v = verifier(httpReturning200(body), jwkProviderForMainKey());
        JsonNode result = v.verify(OAuthProvider.APPLE, "code");

        assertThat(result.get("email_verified").asBoolean()).isFalse();
    }

    @Test
    void appleReturns400_throwsBadCredentials() throws Exception {
        AppleOAuthTokenVerifier v = verifier(httpReturningStatus(400), mock(JwkProvider.class));

        assertThatThrownBy(() -> v.verify(OAuthProvider.APPLE, "bad-code"))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("Apple token exchange failed");
    }

    @Test
    void appleReturns500_throwsIllegalState() throws Exception {
        AppleOAuthTokenVerifier v = verifier(httpReturningStatus(500), mock(JwkProvider.class));

        assertThatThrownBy(() -> v.verify(OAuthProvider.APPLE, "code"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Apple upstream unavailable");
    }

    @Test
    void httpTimeoutException_throwsIllegalState() throws Exception {
        AppleOAuthTokenVerifier v = verifier(
                httpThrowing(new HttpTimeoutException("timed out")),
                mock(JwkProvider.class));

        assertThatThrownBy(() -> v.verify(OAuthProvider.APPLE, "code"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Apple upstream unavailable");
    }

    @Test
    void missingClientId_throwsIllegalState() {
        AppleClientSecretGenerator secretGen = mock(AppleClientSecretGenerator.class);
        // clientId is blank → config missing
        AppleOAuthTokenVerifier v = new AppleOAuthTokenVerifier(
                secretGen, "", REDIRECT_URI, mock(HttpClient.class), mock(JwkProvider.class));

        assertThatThrownBy(() -> v.verify(OAuthProvider.APPLE, "code"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Apple OAuth not configured");
    }

    @Test
    void jwksFetchThrows_throwsIllegalState() throws Exception {
        String idToken = validIdToken("x@x.com", true);
        String body = MAPPER.writeValueAsString(
                MAPPER.createObjectNode().put("id_token", idToken));

        JwkProvider failingJwks = mock(JwkProvider.class);
        when(failingJwks.get(any())).thenThrow(new com.auth0.jwk.JwkException("network error"));

        AppleOAuthTokenVerifier v = verifier(httpReturning200(body), failingJwks);

        assertThatThrownBy(() -> v.verify(OAuthProvider.APPLE, "code"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Apple JWKS fetch failed");
    }

    @Test
    void sanitizedLogging_noTokenOrCodeLeaksOnApple400() throws Exception {
        // Attach a ListAppender to the verifier's Logback logger
        Logger logger = (Logger) LoggerFactory.getLogger(AppleOAuthTokenVerifier.class);
        ListAppender<ILoggingEvent> listAppender = new ListAppender<>();
        listAppender.start();
        logger.addAppender(listAppender);

        final String sentinelAuthCode   = "SECRET_AUTH_CODE_SENTINEL";
        final String sentinelIdToken    = "SECRET_TOKEN_SHOULD_NOT_LEAK";

        try {
            // 400 response with a body that contains an error field only
            @SuppressWarnings("unchecked")
            HttpClient http = mock(HttpClient.class);
            @SuppressWarnings("unchecked")
            HttpResponse<String> response = mock(HttpResponse.class);
            when(response.statusCode()).thenReturn(400);
            // Body contains the error field AND a fake id_token to test for leaks
            when(response.body()).thenReturn(
                    "{\"error\":\"invalid_client\",\"id_token\":\"" + sentinelIdToken + "\"}");
            when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                    .thenReturn(response);

            AppleOAuthTokenVerifier v = verifier(http, mock(JwkProvider.class));

            // replace clientId placeholder with real one; pass the sentinel as the auth code
            AppleClientSecretGenerator secretGen = mock(AppleClientSecretGenerator.class);
            when(secretGen.generate()).thenReturn("dummy-client-secret");
            v = new AppleOAuthTokenVerifier(secretGen, CLIENT_ID, REDIRECT_URI, http, mock(JwkProvider.class));

            final AppleOAuthTokenVerifier finalV = v;
            assertThatThrownBy(() -> finalV.verify(OAuthProvider.APPLE, sentinelAuthCode))
                    .isInstanceOf(BadCredentialsException.class);

            List<ILoggingEvent> logs = listAppender.list;
            // No log should contain the auth code
            assertThat(logs).noneMatch(e -> e.getFormattedMessage().contains(sentinelAuthCode));
            // No log should contain the sentinel id_token string
            assertThat(logs).noneMatch(e -> e.getFormattedMessage().contains(sentinelIdToken));
            // The error field VALUE ("invalid_client") is allowed to appear (per spec)
            // but the raw body must not appear verbatim
        } finally {
            logger.detachAppender(listAppender);
        }
    }
}
