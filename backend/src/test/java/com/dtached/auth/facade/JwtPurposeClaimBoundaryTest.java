package com.dtached.auth.facade;

import com.dtached.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Integration-style tests that lock in the JWT purpose-claim boundary
 * across BOTH sides: {@link JwtService#isTokenValid} used by
 * {@code JwtAuthFilter}, and
 * {@link JwtService#validatePendingAuthTokenAndExtractEmail}
 * used by the 2FA step-up flow.
 *
 * <p>A regression on either side = a 2FA bypass.
 */
class JwtPurposeClaimBoundaryTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(
                "super-secret-key-that-is-at-least-32-chars-for-hs256",
                3_600_000L,   // 1h access
                604_800_000L, // 7d refresh
                300_000L      // 5m pending-auth
        );
    }

    @Test
    @DisplayName("An ACCESS token must NOT be usable as a pending-auth token (blocks 2FA replay)")
    void accessTokenCannotBeReplayedAsPendingAuthToken() {
        String accessToken = jwtService.generateToken("p@test.com", "PLAYER", 0);

        assertThrows(
                io.jsonwebtoken.JwtException.class,
                () -> jwtService.validatePendingAuthTokenAndExtractEmail(accessToken),
                "A regular access token must be rejected at the 2FA endpoint "
                        + "— otherwise an attacker with a 1st-factor bearer skips TOTP."
        );
    }

    @Test
    @DisplayName("A PENDING-AUTH token must NOT be usable as an access token (blocks filter bypass)")
    void pendingAuthTokenCannotEstablishSecurityContext() {
        String pendingAuthToken = jwtService.generatePendingAuthToken("p@test.com");

        assertFalse(
                jwtService.isTokenValid(pendingAuthToken),
                "A pending-auth token must return false from isTokenValid so "
                        + "JwtAuthFilter never establishes a SecurityContext."
        );
        assertFalse(
                jwtService.isAccessToken(pendingAuthToken),
                "isAccessToken must return false for pending-auth tokens."
        );
    }

    @Test
    @DisplayName("A PENDING-AUTH token CAN be consumed at the 2FA endpoint (positive path)")
    void pendingAuthTokenIsAcceptedByStepUpValidation() {
        String pendingAuthToken = jwtService.generatePendingAuthToken("p@test.com");

        String email = jwtService.validatePendingAuthTokenAndExtractEmail(pendingAuthToken);

        assertEquals("p@test.com", email);
    }

    @Test
    @DisplayName("An ACCESS token IS usable as an access token (positive path)")
    void accessTokenIsAcceptedByFilter() {
        String accessToken = jwtService.generateToken("p@test.com", "PLAYER", 0);

        assertTrue(jwtService.isTokenValid(accessToken));
        assertTrue(jwtService.isAccessToken(accessToken));
    }
}
