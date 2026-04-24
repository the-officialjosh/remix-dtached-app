package com.dtached.event.domain.entity;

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
}
