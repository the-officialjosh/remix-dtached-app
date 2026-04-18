package com.dtached.auth.infrastructure.jwt;

import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end boundary test for the JWT purpose claim across BOTH decoders.
 *
 * <p>Uses a real {@link DtachedJwtEncoder} to issue tokens with the same
 * wiring as production, then checks that each decoder enforces its side of
 * the boundary. A regression on either direction is a 2FA bypass.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("smoke")
class PendingAuthPurposeBoundaryTest {

    @Autowired
    private DtachedJwtEncoder jwtEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    @Autowired
    @Qualifier("pendingAuthJwtDecoder")
    private JwtDecoder pendingAuthJwtDecoder;

    @Test
    @DisplayName("Access token must be rejected by the pending-auth decoder — blocks 2FA replay")
    void accessTokenIsRejectedByPendingAuthDecoder() {
        User user = User.builder()
                .id(1L)
                .email("u@test.com")
                .role(UserRole.PLAYER)
                .tokenVersion(0)
                .build();
        String accessToken = jwtEncoder.issueAccessToken(user);

        assertThatThrownBy(() -> pendingAuthJwtDecoder.decode(accessToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Pending-auth token validates cleanly via the pending-auth decoder")
    void pendingAuthTokenIsAcceptedByPendingAuthDecoder() {
        String pendingAuthToken = jwtEncoder.issuePendingAuthToken("u@test.com");

        Jwt jwt = pendingAuthJwtDecoder.decode(pendingAuthToken);

        assertThat(jwt.getSubject()).isEqualTo("u@test.com");
        assertThat(jwt.getClaims().get("purpose")).isEqualTo("pending_auth");
    }

    @Test
    @DisplayName("Pending-auth token must be rejected by the primary (access) decoder — blocks filter bypass")
    void pendingAuthTokenIsRejectedByAccessDecoder() {
        String pendingAuthToken = jwtEncoder.issuePendingAuthToken("u@test.com");

        assertThatThrownBy(() -> jwtDecoder.decode(pendingAuthToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("Impersonation token must be rejected by the pending-auth decoder — impersonation must not bypass 2FA")
    void impersonationTokenIsRejectedByPendingAuthDecoder() {
        User target = User.builder()
                .id(2L)
                .email("target@test.com")
                .role(UserRole.PLAYER)
                .tokenVersion(0)
                .build();
        String impersonationToken = jwtEncoder.issueImpersonationToken(target, "admin@test.com");

        assertThatThrownBy(() -> pendingAuthJwtDecoder.decode(impersonationToken))
                .isInstanceOf(JwtException.class);
    }
}
