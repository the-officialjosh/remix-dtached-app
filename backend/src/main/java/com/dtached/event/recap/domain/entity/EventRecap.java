package com.dtached.event.recap.domain.entity;

import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Post-event narrative recap (issue #807). One per {@link TournamentEvent}.
 * Written in markdown so the admin can draft it once and reuse on the public
 * recap page plus email newsletter exports.
 */
@Entity
@Table(name = "event_recap")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class EventRecap extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "body_markdown", nullable = false, columnDefinition = "TEXT")
    private String bodyMarkdown;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    @Builder.Default
    private RecapStatus status = RecapStatus.DRAFT;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
