package com.dtached.team.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.UUID;
import com.dtached.team.domain.entity.Team;

@Entity
@Table(name = "divisions")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class TeamDivision extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @Column(nullable = false)
    private String name;

    @Column(name = "name_fr")
    private String nameFr;

    @Column(nullable = false)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "player_invite_code", unique = true)
    private String playerInviteCode;

    @Column(name = "coach_invite_code", unique = true)
    private String coachInviteCode;

    @Column(name = "player_code_max_uses")
    @Builder.Default
    private Integer playerCodeMaxUses = 50;

    @Column(name = "player_code_use_count", nullable = false)
    @Builder.Default
    private Integer playerCodeUseCount = 0;

    @Column(name = "coach_code_max_uses")
    @Builder.Default
    private Integer coachCodeMaxUses = 10;

    @Column(name = "coach_code_use_count", nullable = false)
    @Builder.Default
    private Integer coachCodeUseCount = 0;

    /**
     * Generate invite codes based on team tag and division name.
     * Call this before persisting a new division.
     */
    public void generateInviteCodes(String teamTag) {
        String prefix = teamTag != null && teamTag.length() >= 4
                ? teamTag.substring(0, 4).toUpperCase()
                : "TEAM";
        String divName = name.replaceAll("\\s+", "").toUpperCase();
        String rand = UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        this.playerInviteCode = prefix + "-" + divName + "-P-" + rand;
        this.coachInviteCode = prefix + "-" + divName + "-C-" + rand;
    }
}
