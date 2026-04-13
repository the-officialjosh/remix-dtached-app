package com.dtached.dtached.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "divisions")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class TeamDivision {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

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
