package com.dtached.team.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import com.dtached.team.domain.entity.Team;

@Entity
@Table(name = "team_needs")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class TeamNeed extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(nullable = false)
    private String position;

    @Column(nullable = false)
    @Builder.Default
    private Integer count = 1;
}
