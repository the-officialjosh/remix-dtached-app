package com.dtached.auth.infrastructure.jwt;

import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DtachedJwtEncoder#issueImpersonationToken(User, String)}.
 *
 * <p>An impersonation token is a targeted-scope access token: shorter TTL
 * (30 minutes), a {@code purpose=impersonation} marker so audit/validators
 * can distinguish it from a real login, and an {@code admin} claim
 * attributing the acting administrator. Identity-carrying claims
 * ({@code sub}, {@code role}, {@code tv}) still reflect the TARGET user,
 * so downstream authorization behaves as if the admin is the target.
 *
 * <p>Uses the smoke-profile ApplicationContext so the encoder is wired with
 * the production {@link org.springframework.security.oauth2.jwt.JwtEncoder}
 * and symmetric key — same approach as {@link PendingAuthPurposeBoundaryTest}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("smoke")
class DtachedJwtEncoderTest {

    @Autowired
    private DtachedJwtEncoder jwtEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    private static final long EXPECTED_TTL_MS = 1_800_000L;

    private User targetUser() {
        return User.builder()
                .id(42L)
                .email("target@test.com")
                .role(UserRole.PLAYER)
                .tokenVersion(3)
                .build();
    }

    @Test
    @DisplayName("issueImpersonationToken stamps purpose=impersonation")
    void issueImpersonationToken_setsPurposeImpersonation() {
        String token = jwtEncoder.issueImpersonationToken(targetUser(), "admin@test.com");

        Jwt jwt = jwtDecoder.decode(token);

        assertThat(jwt.getClaims().get("purpose")).isEqualTo("impersonation");
    }

    @Test
    @DisplayName("issueImpersonationToken carries the acting admin email in the admin claim")
    void issueImpersonationToken_setsAdminClaim() {
        String token = jwtEncoder.issueImpersonationToken(targetUser(), "admin@test.com");

        Jwt jwt = jwtDecoder.decode(token);

        assertThat(jwt.getClaims().get("admin")).isEqualTo("admin@test.com");
    }

    @Test
    @DisplayName("sub is the target user's email — NOT the admin's")
    void issueImpersonationToken_subIsTargetEmail() {
        String token = jwtEncoder.issueImpersonationToken(targetUser(), "admin@test.com");

        Jwt jwt = jwtDecoder.decode(token);

        assertThat(jwt.getSubject()).isEqualTo("target@test.com");
    }

    @Test
    @DisplayName("TTL is 30 minutes (1,800,000 ms) between iat and exp")
    void issueImpersonationToken_uses30MinuteTtl() {
        String token = jwtEncoder.issueImpersonationToken(targetUser(), "admin@test.com");

        Jwt jwt = jwtDecoder.decode(token);

        Duration ttl = Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt());
        assertThat(ttl.toMillis())
                .as("impersonation TTL should be 30 minutes")
                .isCloseTo(EXPECTED_TTL_MS, org.assertj.core.data.Offset.offset(1_000L));
    }

    @Test
    @DisplayName("role and tv (token version) claims mirror issueAccessToken's shape")
    void issueImpersonationToken_includesRoleAndTokenVersion() {
        String token = jwtEncoder.issueImpersonationToken(targetUser(), "admin@test.com");

        Jwt jwt = jwtDecoder.decode(token);

        assertThat(jwt.getClaims().get("role")).isEqualTo("PLAYER");
        // Nimbus decodes numeric JSON claims to Long; compare by numeric value.
        assertThat(((Number) jwt.getClaims().get("tv")).intValue()).isEqualTo(3);
    }
}
