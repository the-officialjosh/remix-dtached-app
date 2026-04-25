package com.dtached.player.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Per-player privacy defaults applied to public DTOs. One row per player,
 * inserted lazily on first public-profile read. See {@code V86__player_privacy.sql}.
 *
 * <p>Minor-safety defaults (master plan §13 decision 5): when the service
 * layer determines the player is under 18 it sets {@code isMinor=true} and
 * leaves the hide_* flags at their TRUE defaults. Admins can only flip
 * hide_* to FALSE after {@code parentConsentAt} is recorded via the
 * parent-confirmation workflow (future).
 */
@Entity
@Table(name = "player_privacy")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class PlayerPrivacy extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false, unique = true)
    private Player player;

    @Column(name = "is_minor", nullable = false)
    @Builder.Default
    private Boolean isMinor = false;

    @Column(name = "hide_dob", nullable = false)
    @Builder.Default
    private Boolean hideDob = true;

    @Column(name = "hide_city", nullable = false)
    @Builder.Default
    private Boolean hideCity = true;

    @Column(name = "hide_height_weight", nullable = false)
    @Builder.Default
    private Boolean hideHeightWeight = true;

    @Column(name = "hide_parent_contact", nullable = false)
    @Builder.Default
    private Boolean hideParentContact = true;

    @Column(name = "parent_consent_at")
    private LocalDateTime parentConsentAt;

    @Column(name = "parent_consent_by", length = 255)
    private String parentConsentBy;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
