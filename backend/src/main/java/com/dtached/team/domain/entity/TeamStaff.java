package com.dtached.team.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import com.dtached.shared.domain.enums.TeamStaffRole;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;

@Entity
@Table(name = "team_staff", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "team_id"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class TeamStaff extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    @JsonIgnoreProperties("staff")
    private Team team;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private TeamStaffRole role = TeamStaffRole.ASSISTANT_COACH;

    @Column(nullable = false)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "approved_by_user_id")
    private Long approvedByUserId;

}
