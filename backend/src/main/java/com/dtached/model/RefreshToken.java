package com.dtached.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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
}
