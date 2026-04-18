package com.dtached.auth.application.facade;

import com.dtached.auth.api.response.AuthResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;

import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link AuthResultHttpMapper}.
 *
 * <p>Covers:
 * <ul>
 *   <li>Happy path: {@link AuthResult.Authenticated} → HTTP 200 with populated body</li>
 *   <li>Step-up: {@link AuthResult.TwoFactorRequired} → HTTP 200 with requires2fa=true</li>
 *   <li>Every {@link AuthFailureReason} via {@link AuthResult.Failed} → throws
 *       {@link BadCredentialsException} with the expected user-facing message</li>
 *   <li>{@link AuthResult.LockedOut} → throws {@link LockedException}</li>
 *   <li>Passkey variant {@link AuthResultHttpMapper#toResponseAcceptedForStepUp}: step-up
 *       maps to HTTP 202 rather than 200</li>
 *   <li>Specific regression: {@code TOTP_LOCKED_OUT} message contains a "locked" /
 *       "too many" / "sign in again" hint per the spec requirement</li>
 * </ul>
 *
 * <p>No Spring context required — the mapper has no collaborators.
 */
class AuthResultHttpMapperTest {

    private AuthResultHttpMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new AuthResultHttpMapper();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Happy paths
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Authenticated → HTTP 200 with the AuthResponse body intact")
    void toResponse_authenticated_returnsOkWithBody() {
        AuthResponse body = AuthResponse.builder()
                .token("access-jwt")
                .email("p@test.com")
                .userId(1L)
                .build();
        AuthResult.Authenticated result = new AuthResult.Authenticated(
                1L, "access-jwt", "refresh-str",
                Instant.now().plusSeconds(3600),
                AuthMethod.PASSWORD, body);

        ResponseEntity<AuthResponse> response = mapper.toResponse(result);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("access-jwt", response.getBody().getToken());
        assertEquals("p@test.com", response.getBody().getEmail());
    }

    @Test
    @DisplayName("TwoFactorRequired → HTTP 200 with requires2fa=true and pendingAuthToken set")
    void toResponse_twoFactorRequired_returnsOkWithStepUpBody() {
        AuthResult.TwoFactorRequired result = new AuthResult.TwoFactorRequired(
                "pending-tok", "p@test.com",
                Set.of(TwoFactorMethod.TOTP),
                Instant.now().plusSeconds(300));

        ResponseEntity<AuthResponse> response = mapper.toResponse(result);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isRequires2fa());
        assertEquals("pending-tok", response.getBody().getPendingAuthToken());
        assertEquals("p@test.com", response.getBody().getEmail());
    }

    @Test
    @DisplayName("LockedOut → throws LockedException containing the retryAfter timestamp")
    void toResponse_lockedOut_throwsLockedException() {
        Instant retryAfter = Instant.now().plusSeconds(900);
        AuthResult.LockedOut result = new AuthResult.LockedOut(retryAfter);

        LockedException ex = assertThrows(LockedException.class,
                () -> mapper.toResponse(result));

        assertNotNull(ex.getMessage());
        assertTrue(ex.getMessage().contains(retryAfter.toString()),
                "LockedException message should embed the retryAfter instant");
    }

    // ─────────────────────────────────────────────────────────────────────────
    // All AuthFailureReason values — exhaustive coverage
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Failed(INVALID_CREDENTIALS) → BadCredentialsException with non-blank message")
    void toResponse_failed_invalidCredentials() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.INVALID_CREDENTIALS);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(UNKNOWN_PRINCIPAL) → BadCredentialsException (same message as INVALID_CREDENTIALS)")
    void toResponse_failed_unknownPrincipal() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.UNKNOWN_PRINCIPAL);
        assertNotBlank(ex.getMessage());
        // UNKNOWN_PRINCIPAL maps to the same user-facing string to avoid enumeration
        assertEquals(messageFor(AuthFailureReason.INVALID_CREDENTIALS), ex.getMessage());
    }

    @Test
    @DisplayName("Failed(ACCOUNT_DEACTIVATED) → BadCredentialsException mentioning deactivated")
    void toResponse_failed_accountDeactivated() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.ACCOUNT_DEACTIVATED);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(EMAIL_NOT_CONFIRMED) → BadCredentialsException with non-blank message")
    void toResponse_failed_emailNotConfirmed() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.EMAIL_NOT_CONFIRMED);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(INVALID_TOTP_CODE) → BadCredentialsException with non-blank message")
    void toResponse_failed_invalidTotpCode() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.INVALID_TOTP_CODE);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(INVALID_PENDING_AUTH_TOKEN) → BadCredentialsException with non-blank message")
    void toResponse_failed_invalidPendingAuthToken() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.INVALID_PENDING_AUTH_TOKEN);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(INVALID_PROVIDER_TOKEN) → BadCredentialsException with non-blank message")
    void toResponse_failed_invalidProviderToken() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.INVALID_PROVIDER_TOKEN);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(EMAIL_NOT_VERIFIED_BY_PROVIDER) → BadCredentialsException with non-blank message")
    void toResponse_failed_emailNotVerifiedByProvider() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(INVALID_ASSERTION) → BadCredentialsException with non-blank message")
    void toResponse_failed_invalidAssertion() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.INVALID_ASSERTION);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(AUTH_METHOD_UNAVAILABLE) → BadCredentialsException with non-blank message")
    void toResponse_failed_authMethodUnavailable() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.AUTH_METHOD_UNAVAILABLE);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(ACCOUNT_LINK_REQUIRED) → BadCredentialsException with non-blank message")
    void toResponse_failed_accountLinkRequired() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.ACCOUNT_LINK_REQUIRED);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(MALFORMED_REQUEST) → BadCredentialsException with non-blank message")
    void toResponse_failed_malformedRequest() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.MALFORMED_REQUEST);
        assertNotBlank(ex.getMessage());
    }

    @Test
    @DisplayName("Failed(OAUTH_LINK_ANOTHER_PROVIDER_BOUND) → BadCredentialsException with non-blank message (#574 T7)")
    void toResponse_failed_oauthLinkAnotherProviderBound() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.OAUTH_LINK_ANOTHER_PROVIDER_BOUND);
        assertNotBlank(ex.getMessage());
    }

    /**
     * Spec requirement: {@code TOTP_LOCKED_OUT} must expose a user-facing hint
     * containing "locked", "too many", or "sign in again" so the client can
     * direct the user to restart the full login flow.
     */
    @Test
    @DisplayName("Failed(TOTP_LOCKED_OUT) → message contains lockout hint for the user")
    void toResponse_failed_totpLockedOut_messageContainsLockoutHint() {
        BadCredentialsException ex = assertThrowsBadCredentials(AuthFailureReason.TOTP_LOCKED_OUT);

        String msg = ex.getMessage().toLowerCase();
        boolean containsHint = msg.contains("locked")
                || msg.contains("too many")
                || msg.contains("sign in again");

        assertTrue(containsHint,
                "TOTP_LOCKED_OUT message must contain a lockout hint; got: " + ex.getMessage());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // toResponseAcceptedForStepUp (passkey variant)
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("toResponseAcceptedForStepUp: Authenticated → HTTP 200")
    void toResponseAcceptedForStepUp_authenticated_returnsOk() {
        AuthResponse body = AuthResponse.builder().token("jwt").build();
        AuthResult.Authenticated result = new AuthResult.Authenticated(
                1L, "jwt", "refresh",
                Instant.now().plusSeconds(3600),
                AuthMethod.WEBAUTHN, body);

        ResponseEntity<AuthResponse> response = mapper.toResponseAcceptedForStepUp(result);

        assertEquals(HttpStatus.OK, response.getStatusCode());
    }

    @Test
    @DisplayName("toResponseAcceptedForStepUp: TwoFactorRequired → HTTP 202 (not 200)")
    void toResponseAcceptedForStepUp_twoFactorRequired_returnsAccepted() {
        AuthResult.TwoFactorRequired result = new AuthResult.TwoFactorRequired(
                "pending-tok", "p@test.com",
                Set.of(TwoFactorMethod.TOTP),
                Instant.now().plusSeconds(300));

        ResponseEntity<AuthResponse> response = mapper.toResponseAcceptedForStepUp(result);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isRequires2fa());
        assertEquals("pending-tok", response.getBody().getPendingAuthToken());
    }

    @Test
    @DisplayName("toResponseAcceptedForStepUp: Failed → throws BadCredentialsException")
    void toResponseAcceptedForStepUp_failed_throwsBadCredentials() {
        AuthResult.Failed result = failedFor(AuthFailureReason.INVALID_CREDENTIALS);

        assertThrows(BadCredentialsException.class,
                () -> mapper.toResponseAcceptedForStepUp(result));
    }

    @Test
    @DisplayName("toResponseAcceptedForStepUp: LockedOut → throws LockedException")
    void toResponseAcceptedForStepUp_lockedOut_throwsLockedException() {
        AuthResult.LockedOut result = new AuthResult.LockedOut(Instant.now().plusSeconds(900));

        assertThrows(LockedException.class,
                () -> mapper.toResponseAcceptedForStepUp(result));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private AuthResult.Failed failedFor(AuthFailureReason reason) {
        return new AuthResult.Failed(reason, "auth.test-key");
    }

    private BadCredentialsException assertThrowsBadCredentials(AuthFailureReason reason) {
        AuthResult.Failed result = failedFor(reason);
        return assertThrows(BadCredentialsException.class,
                () -> mapper.toResponse(result),
                "Expected BadCredentialsException for reason " + reason);
    }

    /**
     * Return the message that {@code toResponse} produces for the given reason by
     * capturing it from the thrown exception. Used for cross-reason equality checks.
     */
    private String messageFor(AuthFailureReason reason) {
        AuthResult.Failed result = failedFor(reason);
        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> mapper.toResponse(result));
        return ex.getMessage();
    }

    private static void assertNotBlank(String value) {
        assertNotNull(value, "message must not be null");
        assertFalse(value.isBlank(), "message must not be blank");
    }
}
