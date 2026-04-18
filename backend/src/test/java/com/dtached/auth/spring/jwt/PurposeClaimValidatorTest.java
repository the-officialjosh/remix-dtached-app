package com.dtached.auth.infrastructure.jwt;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the purpose-claim boundary on the access-token path.
 *
 * <p>These mirror the classic {@code JwtPurposeClaimBoundaryTest} guarantees
 * but against the new Spring Security validator. A regression here = a 2FA
 * bypass (pending-auth token accepted as access token).
 */
class PurposeClaimValidatorTest {

    private final PurposeClaimValidator validator = new PurposeClaimValidator();

    private Jwt buildJwt(Object purposeValue) {
        Map<String, Object> claims = purposeValue == null
                ? Map.of("sub", "user@test.com")
                : Map.of("sub", "user@test.com", "purpose", purposeValue);
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject("user@test.com")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claims(c -> c.putAll(claims))
                .build();
    }

    @Test
    @DisplayName("purpose=access passes validation")
    void purposeAccessIsAccepted() {
        OAuth2TokenValidatorResult result = validator.validate(buildJwt("access"));
        assertFalse(result.hasErrors(), "purpose=access must pass");
    }

    @Test
    @DisplayName("Missing purpose claim passes (legacy tokens pre-RFC-D)")
    void missingPurposeIsAccepted() {
        OAuth2TokenValidatorResult result = validator.validate(buildJwt(null));
        assertFalse(result.hasErrors(),
                "Legacy tokens without a purpose claim must still validate "
                        + "to avoid forced re-login on Phase 1 deploy.");
    }

    @Test
    @DisplayName("purpose=pending_auth is REJECTED on the access path (2FA bypass defense)")
    void purposePendingAuthIsRejected() {
        OAuth2TokenValidatorResult result = validator.validate(buildJwt("pending_auth"));
        assertTrue(result.hasErrors(),
                "A pending-auth token must be rejected on the access path — "
                        + "otherwise a 1st-factor bearer skips TOTP.");
    }

    @Test
    @DisplayName("purpose=impersonation passes validation (admin-acting-as-user session)")
    void purposeImpersonationIsAccepted() {
        OAuth2TokenValidatorResult result = validator.validate(buildJwt("impersonation"));
        assertFalse(result.hasErrors(),
                "impersonation tokens must be accepted on the access path — "
                        + "the admin is acting as the target user, so protected "
                        + "endpoints must honour the bearer.");
    }

    @Test
    @DisplayName("Unknown purpose values are rejected")
    void unknownPurposeIsRejected() {
        OAuth2TokenValidatorResult result = validator.validate(buildJwt("something-else"));
        assertTrue(result.hasErrors(),
                "Any purpose claim other than 'access' or 'impersonation' must be rejected on the "
                        + "access path to avoid leaking special-purpose tokens.");
    }
}
