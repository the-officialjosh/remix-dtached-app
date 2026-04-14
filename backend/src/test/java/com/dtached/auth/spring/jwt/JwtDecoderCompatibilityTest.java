package com.dtached.auth.spring.jwt;

import com.dtached.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CRITICAL backward-compatibility test.
 *
 * <p>A JWT produced by the legacy JJWT-based {@link JwtService} (the
 * pre-Phase-1 issuance path) MUST still validate cleanly via the new
 * Nimbus-based {@link JwtDecoder}. This is the "no forced re-login"
 * promise of RFC E Phase 1 — users logged in pre-deploy must continue
 * working post-deploy without re-authenticating.
 *
 * <p>If this test ever fails on a PR, Phase 1 CANNOT ship — the deploy
 * would invalidate every live session in production.
 */
class JwtDecoderCompatibilityTest {

    private static final String SECRET =
            "test-secret-key-for-jwt-that-must-be-at-least-256-bits-long-1234567890";

    private JwtService legacy;
    private JwtDecoder newDecoder;

    @BeforeEach
    void setUp() {
        // Legacy JJWT issuer — mirrors production construction exactly
        legacy = new JwtService(
                SECRET,
                3_600_000L,   // 1h access
                604_800_000L, // 7d refresh
                300_000L      // 5m pending-auth
        );

        // New Nimbus-based decoder — same secret + purpose-claim guard. The
        // algorithm is selected from the secret's byte length so it matches
        // what JJWT's Keys.hmacShaKeyFor() would pick for the same bytes.
        // This 70-byte secret => HS512.
        byte[] secretBytes = SECRET.getBytes(StandardCharsets.UTF_8);
        var macAlgorithm = JwtBeansConfig.selectMacAlgorithm(secretBytes.length);
        String jcaName = "HmacSHA" + macAlgorithm.getName().substring(2);
        SecretKey key = new SecretKeySpec(secretBytes, jcaName);
        newDecoder = JwtBeansConfig.buildAccessTokenDecoder(key, macAlgorithm);
    }

    @Test
    @DisplayName("Legacy JwtService-issued access token parses cleanly via new JwtDecoder")
    void legacyAccessTokenValidatesThroughNewDecoder() {
        String legacyToken = legacy.generateToken("seed@example.com", "PLAYER", 7);

        Jwt parsed = newDecoder.decode(legacyToken);

        assertEquals("seed@example.com", parsed.getSubject());
        assertEquals("PLAYER", parsed.getClaim("role"));
        // Nimbus numeric claims are Long; the runtime value survives round-trip.
        assertEquals(7L, ((Number) parsed.getClaim("tv")).longValue());
        assertEquals("access", parsed.getClaim("purpose"));
        assertNotNull(parsed.getIssuedAt());
        assertNotNull(parsed.getExpiresAt());
    }

    @Test
    @DisplayName("Legacy pending-auth token is REJECTED on the access path")
    void legacyPendingAuthTokenIsRejectedOnAccessPath() {
        String pendingAuthToken = legacy.generatePendingAuthToken("seed@example.com");

        assertThrows(
                org.springframework.security.oauth2.jwt.JwtValidationException.class,
                () -> newDecoder.decode(pendingAuthToken),
                "A legacy pending-auth token must be rejected by the new "
                        + "JwtDecoder on the access path (PurposeClaimValidator "
                        + "must fail). Otherwise this is a 2FA bypass.");
    }

    @Test
    @DisplayName("Legacy token with token-version 0 still parses")
    void legacyTokenWithDefaultTokenVersionParses() {
        String legacyToken = legacy.generateToken("user@test.com", "COACH", 0);

        Jwt parsed = newDecoder.decode(legacyToken);

        assertEquals("user@test.com", parsed.getSubject());
        assertEquals("COACH", parsed.getClaim("role"));
        assertEquals(0L, ((Number) parsed.getClaim("tv")).longValue());
    }
}
