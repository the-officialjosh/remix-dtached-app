package com.dtached.sponsor.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * One row per recorded sponsor click (J.7 / #857). Lives alongside the
 * aggregated counter on {@link SponsorPlacement#getClickCount()} so that
 * analytics consumers can reconstruct per-day / per-IP-bucket breakdowns
 * without changing the hot-path UPDATE.
 *
 * <p>Foreign keys are stored as plain {@code Long} columns rather than
 * {@code @ManyToOne} associations — clicks are write-mostly and we never
 * navigate to the parent from the entity, so the lighter mapping avoids
 * Hibernate proxy initialisation on every insert.
 *
 * <p>{@code ipHash} / {@code userAgentHash} are SHA-256 digests written by
 * the application layer — raw IP/UA strings must never reach the database.
 * Both columns are nullable so a missing UA header (curl, server-side
 * follower) doesn't reject the insert.
 */
@Entity
@Table(name = "sponsor_click_event")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class SponsorClickEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "sponsor_placement_id", nullable = false)
    private Long sponsorPlacementId;

    @Column(name = "event_id")
    private Long eventId;

    @Column(name = "normalized_url", nullable = false, length = 2048)
    private String normalizedUrl;

    @Column(name = "ip_hash", length = 64)
    private String ipHash;

    @Column(name = "user_agent_hash", length = 64)
    private String userAgentHash;

    @CreationTimestamp
    @Column(name = "clicked_at", nullable = false, updatable = false)
    private LocalDateTime clickedAt;
}
