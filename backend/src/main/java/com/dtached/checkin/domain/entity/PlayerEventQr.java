package com.dtached.checkin.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * QR token metadata for on-site event check-in (issue #779 H.1).
 *
 * <p>One row per {@code PlayerEventRegistration} — the FK is kept as a plain
 * {@code Long} so the checkin module never imports {@code registration.domain.entity..}
 * (matches the {@code Payment.eventRegistrationId} precedent). Redemption is
 * server-side only: the client holds a signed token, but the {@code redeemed_at}
 * column is the source of truth for "already checked in".
 */
@Entity
@Table(name = "player_event_qr")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class PlayerEventQr extends BaseEntity {

    @Column(name = "player_event_registration_id", nullable = false)
    private Long playerEventRegistrationId;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "redeemed_at")
    private LocalDateTime redeemedAt;

    @Column(name = "revoked_at")
    private LocalDateTime revokedAt;

    @Column(name = "revoked_by")
    private Long revokedByUserId;

    @Column(name = "revoked_reason", length = 128)
    private String revokedReason;
}
