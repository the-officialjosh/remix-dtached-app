package com.dtached.model;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class RefreshToken extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String token;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(nullable = false)
    @Builder.Default
    private Boolean revoked = false;

    @Column(name = "created_at")
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * Identifies the rotation chain this token belongs to (#357).
     *
     * <p>A fresh login generates a new UUID; each rotation carries the parent
     * token's {@code familyId} forward. When a revoked member of the family is
     * replayed, {@link com.dtached.auth.facade.impl.DefaultAuthenticationFacade}
     * revokes every active token sharing this id — the RFC 6749 §10.4 response
     * to a detected rotation-chain anomaly.
     */
    @Column(name = "family_id", nullable = false)
    @Builder.Default
    private UUID familyId = UUID.randomUUID();

    public boolean isExpired() {
        return expiresAt.isBefore(LocalDateTime.now());
    }

    public boolean isUsable() {
        return !revoked && !isExpired();
    }

    /**
     * Revoke this refresh token.
     *
     * <p>Flips {@code revoked} to {@code true} so {@link #isUsable()} returns false on
     * any subsequent presentation of the token. Centralizing the transition here means
     * callers (auth facade rotation, logout, family-replay sweep — see
     * {@link com.dtached.auth.facade.impl.DefaultAuthenticationFacade}) delegate a
     * single state change to the entity instead of flipping a raw boolean setter, and
     * the invariant "revocation is one-way" is enforced in one place.
     *
     * @throws IllegalStateException if the token is already revoked (no-op double-revoke
     *                               is refused so accidental duplicate calls surface
     *                               loudly during audit/replay handling)
     */
    public void revoke() {
        if (Boolean.TRUE.equals(this.revoked)) {
            throw new IllegalStateException("RefreshToken is already revoked");
        }
        this.revoked = true;
    }
}
