package com.dtached.checkin.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * HMAC signing secret used by {@code QrTokenService} (issue #795 H.2).
 *
 * <p>Rotation model: a row transitions {@code ACTIVE → DEPRECATED → REVOKED}.
 * At most one row may be {@code ACTIVE} at a time — enforced at the DB level
 * by the partial unique index created in migration V97. {@code DEPRECATED}
 * secrets continue to verify in-flight tokens so a rotation does not require
 * every client to re-issue immediately.
 *
 * <p>Intentionally does not extend {@code BaseEntity} — the audit {@code
 * created_at} column is managed by Postgres {@code DEFAULT CURRENT_TIMESTAMP}
 * rather than Hibernate so a DBA manually rotating the secret gets the same
 * timestamp behaviour.
 */
@Entity
@Table(name = "qr_signing_secret")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
public class QrSigningSecret {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "label", nullable = false, unique = true, length = 64)
    private String label;

    @Column(name = "secret_value", nullable = false, length = 512)
    private String secretValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private QrSigningSecretStatus status;

    @Column(name = "activated_at", nullable = false)
    private LocalDateTime activatedAt;

    @Column(name = "deprecated_at")
    private LocalDateTime deprecatedAt;

    @Column(name = "rotated_by")
    private Long rotatedByUserId;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
