package com.dtached.event.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * A non-match agenda entry on an event's schedule (#968) — e.g. "Player
 * Registration", "Media Day", "Lineman 1on1". Distinct from {@link Game} so a
 * Game stays strictly two-teams; agenda items carry only a time + label and are
 * merged into the public schedule alongside games, ordered by {@code startTime}.
 */
@Entity
@Table(name = "event_schedule_items")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class EventScheduleItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @Column(name = "start_time", nullable = false)
    private LocalDateTime startTime;

    @Column(nullable = false)
    private String label;

    @Column(name = "label_fr")
    private String labelFr;

    private String location;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;
}
