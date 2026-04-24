package com.dtached.event.domain.entity;

import com.dtached.event.domain.enums.PeriodFormat;
import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "event_divisions")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class EventDivision extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @Column(nullable = false)
    private String name;

    @Column(name = "name_fr")
    private String nameFr;

    @Column(name = "age_group")
    private String ageGroup;

    @Column(name = "max_teams")
    private Integer maxTeams;

    private String format;

    @Column(length = 120)
    private String slug;

    /**
     * Period format for games in this division (plan C.5 / #754). Drives
     * max period validation and clock reset duration.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "period_format", nullable = false)
    @Builder.Default
    private PeriodFormat periodFormat = PeriodFormat.TWO_HALVES;

    /**
     * Per-period duration in seconds. {@link GameClockService#RESET} snaps
     * the clock to this value. 1200s (20 min) is the 7v7 default.
     */
    @Column(name = "period_duration_seconds", nullable = false)
    @Builder.Default
    private Integer periodDurationSeconds = 1200;
}
