package com.dtached.auth.spring.jwt;

import com.dtached.model.User;
import com.dtached.model.enums.UserRole;
import com.dtached.security.JwtService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Compatibility test for {@link DtachedJwtEncoder} — the RFC E Phase 1
 * replacement for {@link JwtService#generateToken} / {@code generatePendingAuthToken}.
 *
 * <p>Three locked-in guarantees:
 * <ul>
 *   <li>Access tokens issued by the new encoder validate via the NEW decoder
 *       (round-trip).</li>
 *   <li>Access tokens issued by the new encoder ALSO validate via the LEGACY
 *       {@link JwtService#isTokenValid(String)} / {@code extractEmail} path
 *       (forward-compat for a Phase 1 rollback window).</li>
 *   <li>Pending-auth tokens carry {@code purpose=pending_auth} and are
 *       rejected on the access path by {@link PurposeClaimValidator}.</li>
 * </ul>
 */
class DtachedJwtEncoderCompatibilityTest {

    private static final String SECRET =
            "test-secret-key-for-jwt-that-must-be-at-least-256-bits-long-1234567890";
    private static final long ACCESS_TTL_MS = 3_600_000L;
    private static final long PENDING_TTL_MS = 300_000L;
    private static final long REFRESH_TTL_MS = 604_800_000L;

    private DtachedJwtEncoder encoder;
    private JwtService legacy;
    private JwtDecoder newDecoder;

    @BeforeEach
    void setUp() {
        byte[] secretBytes = SECRET.getBytes(StandardCharsets.UTF_8);
        MacAlgorithm alg = JwtBeansConfig.selectMacAlgorithm(secretBytes.length);
        String jcaName = "HmacSHA" + alg.getName().substring(2);
        SecretKey key = new SecretKeySpec(secretBytes, jcaName);

        NimbusJwtEncoder nimbusEncoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        encoder = new DtachedJwtEncoder(
                nimbusEncoder, alg, ACCESS_TTL_MS, PENDING_TTL_MS, REFRESH_TTL_MS);

        legacy = new JwtService(SECRET, ACCESS_TTL_MS, REFRESH_TTL_MS, PENDING_TTL_MS);
        newDecoder = JwtBeansConfig.buildAccessTokenDecoder(key, alg);
    }

    @Test
    @DisplayName("DtachedJwtEncoder.issueAccessToken round-trips through the new decoder")
    void issuedAccessTokenDecodesViaNewDecoder() {
        User user = User.builder()
                .id(1L)
                .email("coach@test.com")
                .role(UserRole.COACH)
                .tokenVersion(3)
                .build();

        String token = encoder.issueAccessToken(user);
        Jwt parsed = newDecoder.decode(token);

        assertEquals("coach@test.com", parsed.getSubject());
        assertEquals("COACH", parsed.getClaim("role"));
        assertEquals(3L, ((Number) parsed.getClaim("tv")).longValue());
        assertEquals("access", parsed.getClaim("purpose"));
        assertNotNull(parsed.getIssuedAt());
        assertNotNull(parsed.getExpiresAt());
    }

    @Test
    @DisplayName("DtachedJwtEncoder-issued access token is accepted by legacy JwtService (forward compat)")
    void issuedAccessTokenIsAcceptedByLegacyJwtService() {
        User user = User.builder()
                .id(1L)
                .email("coach@test.com")
                .role(UserRole.COACH)
                .tokenVersion(3)
                .build();

        String token = encoder.issueAccessToken(user);

        assertTrue(legacy.isTokenValid(token),
                "A new-path token must still validate via the legacy JwtService "
                        + "so a rollback to the old filter path during Phase 1 is safe.");
        assertTrue(legacy.isAccessToken(token));
        assertEquals("coach@test.com", legacy.extractEmail(token));
        assertEquals("COACH", legacy.extractRole(token));
        assertEquals(3, (int) legacy.extractTokenVersion(token));
        assertEquals("access", legacy.extractPurpose(token));
    }

    @Test
    @DisplayName("DtachedJwtEncoder.issueAccessToken handles null role (UNCONFIRMED)")
    void issuedAccessTokenHandlesNullRole() {
        User user = User.builder()
                .id(1L)
                .email("newuser@test.com")
                .role(null) // pre-role-selection state
                .tokenVersion(0)
                .build();

        String token = encoder.issueAccessToken(user);
        Jwt parsed = newDecoder.decode(token);

        assertEquals("newuser@test.com", parsed.getSubject());
        assertEquals("UNCONFIRMED", parsed.getClaim("role"));
    }

    @Test
    @DisplayName("DtachedJwtEncoder.issuePendingAuthToken stamps purpose=pending_auth")
    void issuedPendingAuthTokenIsStampedWithCorrectPurpose() {
        String token = encoder.issuePendingAuthToken("user@test.com");

        // Must validate via the legacy pending-auth path
        String email = legacy.validatePendingAuthTokenAndExtractEmail(token);
        assertEquals("user@test.com", email);
    }

    @Test
    @DisplayName("DtachedJwtEncoder.issuePendingAuthToken is REJECTED by the access-path decoder")
    void issuedPendingAuthTokenIsRejectedOnAccessPath() {
        String token = encoder.issuePendingAuthToken("user@test.com");

        assertThrows(
                org.springframework.security.oauth2.jwt.JwtValidationException.class,
                () -> newDecoder.decode(token),
                "A freshly-minted pending-auth token MUST NOT be accepted by the "
                        + "access-path decoder — that would be a 2FA bypass.");
    }

    @Test
    @DisplayName("DtachedJwtEncoder.issueRefreshToken produces opaque random strings")
    void issuedRefreshTokenIsOpaqueAndUnique() {
        String a = encoder.issueRefreshToken();
        String b = encoder.issueRefreshToken();

        assertNotNull(a);
        assertFalse(a.isBlank());
        assertNotEquals(a, b, "Refresh tokens must be unique");
        // Matches the legacy UUID-pair convention — all lowercase hex, 64 chars
        assertTrue(a.matches("[a-f0-9]{64}"),
                "Refresh token must match legacy shape: 2x UUID-with-dashes-stripped");
    }

    @Test
    @DisplayName("Access TTL exposed via getAccessExpirationMs matches configured value")
    void accessTtlExposedForAuthResultExpiryField() {
        assertEquals(ACCESS_TTL_MS, encoder.getAccessExpirationMs());
    }

    @Test
    @DisplayName("Refresh TTL exposed via getRefreshExpirationMs matches configured value")
    void refreshTtlExposed() {
        assertEquals(REFRESH_TTL_MS, encoder.getRefreshExpirationMs());
    }
}
