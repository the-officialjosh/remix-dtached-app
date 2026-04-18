package com.dtached.auth.domain.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.auth.domain.entity.RefreshToken;

/**
 * Pure Java unit tests for {@link RefreshToken#revoke()}.
 *
 * <p>Verifies that the behavior method encapsulates the one-way transition
 * {@code revoked = true} and refuses a double-revoke so that accidental
 * duplicate calls (e.g. logout racing with rotation) surface loudly instead
 * of silently re-stamping the same field.
 *
 * <p>These tests run without Spring context — a {@code RefreshToken} is just
 * built via the Lombok builder and assertions are made directly on field
 * values.
 *
 * @see com.dtached.auth.application.facade.impl.DefaultAuthenticationFacade — delegates
 *      to this method during refresh-rotation and replay-detection paths
 */
class RefreshTokenRevokeTest {

    @Test
    @DisplayName("revoke() flips revoked to true on a live token")
    void revoke_flipsRevokedFlag() {
        RefreshToken token = RefreshToken.builder()
                .token("tok-abc")
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build();

        token.revoke();

        assertThat(token.getRevoked()).isTrue();
        assertThat(token.isUsable()).isFalse();
    }

    @Test
    @DisplayName("revoke() throws IllegalStateException when the token is already revoked")
    void revoke_throwsWhenAlreadyRevoked() {
        RefreshToken token = RefreshToken.builder()
                .token("tok-abc")
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(true)
                .build();

        assertThatThrownBy(token::revoke)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already revoked");
    }

    @Test
    @DisplayName("revoke() does not change expiry, token string, or family id")
    void revoke_doesNotTouchUnrelatedFields() {
        java.util.UUID familyId = java.util.UUID.randomUUID();
        LocalDateTime expiry = LocalDateTime.now().plusDays(7);
        RefreshToken token = RefreshToken.builder()
                .token("tok-abc")
                .expiresAt(expiry)
                .familyId(familyId)
                .revoked(false)
                .build();

        token.revoke();

        assertThat(token.getToken()).isEqualTo("tok-abc");
        assertThat(token.getExpiresAt()).isEqualTo(expiry);
        assertThat(token.getFamilyId()).isEqualTo(familyId);
    }
}
