package com.dtached.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLRestriction;

import java.util.ArrayList;
import java.util.List;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Entity
@Table(name = "teams")
@SQLRestriction("deleted_at IS NULL")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Team {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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

    // Relationships
    @OneToMany(mappedBy = "team", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    @JsonIgnoreProperties("team")
    private List<Player> players = new ArrayList<>();

    @OneToMany(mappedBy = "team", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<TeamStaff> staff = new ArrayList<>();

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    // --- Bidirectional relationship helpers (issue #243) -------------------
    // Symmetric counterparts to Player.assignToTeam / removeFromTeam. Keep the
    // inverse collection in sync when callers prefer to work from the Team
    // side (e.g. team.addPlayer(p) during roster assembly).

    /**
     * Adds a player to this team's roster, keeping both sides of the
     * bidirectional relationship in sync. If the player already belonged to
     * another team, they are moved off that roster first.
     */
    public void addPlayer(Player player) {
        if (player == null) {
            return;
        }
        player.assignToTeam(this);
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
