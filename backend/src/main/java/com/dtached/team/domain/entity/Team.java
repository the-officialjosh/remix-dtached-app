package com.dtached.team.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.ArrayList;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.player.domain.entity.Player;

@Entity
@Table(name = "teams")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class Team extends SoftDeletableEntity {

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    @Builder.Default
    private String type = "7v7";

    @Column(name = "logo_url")
    private String logoUrl;

    private String city;

    @Column(name = "province_state")
    private String provinceState;

    private String bio;

    @Column(nullable = false)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "roster_locked", nullable = false)
    @Builder.Default
    private Boolean rosterLocked = false;

    @Column(name = "team_tag", unique = true)
    private String teamTag;

    @Column(nullable = false) @Builder.Default private Integer gp = 0;
    @Column(nullable = false) @Builder.Default private Integer wins = 0;
    @Column(nullable = false) @Builder.Default private Integer losses = 0;
    @Column(nullable = false) @Builder.Default private Integer ties = 0;
    @Column(nullable = false) @Builder.Default private Integer pts = 0;
    @Column(nullable = false) @Builder.Default private Integer pf = 0;
    @Column(nullable = false) @Builder.Default private Integer pa = 0;
    @Column(nullable = false) @Builder.Default private Integer pd = 0;

    @Column(name = "banner_url")
    private String bannerUrl;

    @Column(name = "primary_color")
    private String primaryColor;

    @Column(name = "secondary_color")
    private String secondaryColor;

    @Column(unique = true, length = 120)
    private String slug;

    // Relationships
    @OneToMany(mappedBy = "team", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    @JsonIgnoreProperties("team")
    private List<Player> players = new ArrayList<>();

    @OneToMany(mappedBy = "team", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<TeamStaff> staff = new ArrayList<>();

    // --- Bidirectional relationship helpers (issue #243) -------------------
    // Symmetric counterparts to Player.assignToTeam / removeFromTeam. Keep the
    // inverse collection in sync when callers prefer to work from the Team
    // side (e.g. team.addPlayer(p) during roster assembly).

    /**
     * Adds a player to this team's roster, keeping both sides of the
     * bidirectional relationship in sync and transitioning the player's status
     * to {@code ON_TEAM}. If the player already belonged to another team, they
     * are moved off that roster first.
     *
     * <p>Encapsulates the "join a team" state transition called for in issue
     * #200: previously services did
     * {@code team.getPlayers().add(p); p.setTeam(team); p.setStatus("ON_TEAM")}
     * as three separate calls, with every caller required to remember the
     * status flip. Centralizing it here guarantees the status invariant (a
     * player with a team is never {@code FREE_AGENT}) holds wherever callers
     * go through this method.
     */
    public void addPlayer(Player player) {
        if (player == null) {
            return;
        }
        player.assignToTeam(this);
        player.setStatus("ON_TEAM");
    }

    /**
     * Removes a player from this team's roster, keeping both sides in sync.
     * No-op if the player is not on this team.
     */
    public void removePlayer(Player player) {
        if (player == null || player.getTeam() != this) {
            return;
        }
        player.removeFromTeam();
    }
}
