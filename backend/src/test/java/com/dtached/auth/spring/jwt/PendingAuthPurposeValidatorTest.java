package com.dtached.auth.infrastructure.jwt;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PendingAuthPurposeValidatorTest {

    private final PendingAuthPurposeValidator validator = new PendingAuthPurposeValidator();

    @Test
    @DisplayName("purpose=pending_auth → success")
    void pendingAuthPasses() {
        Jwt jwt = jwtWithPurpose("pending_auth");
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        assertThat(result.hasErrors()).isFalse();
    }

    @Test
    @DisplayName("purpose=access → fails (access token must not unlock 2FA endpoint)")
    void accessTokenIsRejected() {
        Jwt jwt = jwtWithPurpose("access");
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        assertThat(result.hasErrors()).isTrue();
        assertThat(result.getErrors()).anyMatch(e -> e.getErrorCode().equals("invalid_purpose_claim"));
    }

    @Test
    @DisplayName("purpose claim absent (legacy token) → fails")
    void missingPurposeClaimIsRejected() {
        Jwt jwt = jwtWithoutPurpose();
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        assertThat(result.hasErrors()).isTrue();
    }

    @Test
    @DisplayName("unknown purpose value → fails")
    void unknownPurposeIsRejected() {
        Jwt jwt = jwtWithPurpose("refresh");
        OAuth2TokenValidatorResult result = validator.validate(jwt);
        assertThat(result.hasErrors()).isTrue();
    }

    private Jwt jwtWithPurpose(String purpose) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "u@test.com");
        claims.put("purpose", purpose);
        return buildJwt(claims);
    }

    private Jwt jwtWithoutPurpose() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "u@test.com");
        return buildJwt(claims);
    }

    private Jwt buildJwt(Map<String, Object> claims) {
        return new Jwt("token-value",
                Instant.now(),
                Instant.now().plusSeconds(300),
                Map.of("alg", "HS256"),
                claims);
    }
}
