package com.dtached.player.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.Division;
import com.dtached.team.domain.entity.Team;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "players")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class Player extends SoftDeletableEntity {

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    @JsonIgnoreProperties({"players", "staff"})
    private Team team;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    private String dob;
    private String gender;
    private String position;

    @Column(name = "team_position")
    private String teamPosition;
    private String height;
    private String weight;
    private String city;

    @Column(name = "province_state")
    private String provinceState;

    @Column(name = "photo_url")
    private String photoUrl;

    /**
     * Action-shot photo for the 3D player card (issue #933). Independent
     * from {@link #photoUrl}, which is the 1:1 profile headshot — the card
     * uses a taller aspect (~2.5:3.5) so the two photos serve different
     * crops. Falls back to {@code photoUrl} client-side when null.
     */
    @Column(name = "card_photo_url")
    private String cardPhotoUrl;

    @Column(name = "event_type")
    private String eventType;

    @Column(name = "plan_package")
    private String planPackage;

    @Column(name = "jersey_size")
    private String jerseySize;

    @Column(name = "shorts_size")
    private String shortsSize;

    @Column(name = "video_url")
    private String videoUrl;

    private Integer number;

    @Column(nullable = false)
    @Builder.Default
    private String status = "FREE_AGENT";

    @Column(name = "is_verified", nullable = false)
    @Builder.Default
    private Boolean isVerified = false;

    @Column(name = "membership_status", nullable = false)
    @Builder.Default
    private String membershipStatus = "ACTIVE";

    @Column(name = "jersey_confirmed", nullable = false)
    @Builder.Default
    private Boolean jerseyConfirmed = false;

    @Column(name = "player_tag", unique = true)
    private String playerTag;

    @Column(columnDefinition = "TEXT")
    private String bio;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_division", length = 10)
    private Division preferredDivision;

    @Column(name = "school_club")
    private String schoolClub;

    @Column(name = "open_to_offers", nullable = false)
    @Builder.Default
    private Boolean openToOffers = false;

    @Column(name = "free_agent_visible", nullable = false)
    @Builder.Default
    private Boolean freeAgentVisible = false;

    @Column(name = "emergency_contact")
    private String emergencyContact;

    @Column(name = "emergency_phone")
    private String emergencyPhone;

    @Column(name = "waiver_status", nullable = false)
    @Builder.Default
    private String waiverStatus = "PENDING";

    @Column(name = "waiver_envelope_id")
    private String waiverEnvelopeId;

    @Column(name = "waiver_signed_at")
    private LocalDateTime waiverSignedAt;

    @Column(name = "active_card_tier", nullable = false)
    @Builder.Default
    private Integer activeCardTier = 1;

    @Column(name = "max_unlocked_card_tier", nullable = false)
    @Builder.Default
    private Integer maxUnlockedCardTier = 1;

    @Column(name = "scouting_slug", unique = true, length = 120)
    private String scoutingSlug;

    @Column(name = "graduation_year")
    private Integer graduationYear;

    @Column(name = "team_history")
    @JdbcTypeCode(SqlTypes.JSON)
    private String teamHistory;

    @Column(name = "awards")
    @JdbcTypeCode(SqlTypes.JSON)
    private String awards;

    /**
     * Public visibility flag for the scouting profile (issue #790, F.10).
     *
     * <p>New or edited profiles default to {@code false} and only flip to
     * {@code true} when an admin approves the profile via the review queue.
     */
    @Column(name = "is_public", nullable = false)
    @Builder.Default
    private Boolean isPublic = false;

    // --- Admin-entered season stat totals (#976) ---------------------------
    // Flat aggregate stats an admin sets from the dashboard stat editor; shown
    // on the player cards / profile. Independent of the per-game PlayerGameStat
    // system that powers event leaderboards and scouting career stats.

    @Column(name = "total_yards", nullable = false)
    @Builder.Default
    private Integer totalYards = 0;

    @Column(name = "total_catches", nullable = false)
    @Builder.Default
    private Integer totalCatches = 0;

    @Column(name = "total_touchdowns", nullable = false)
    @Builder.Default
    private Integer totalTouchdowns = 0;

    @Column(name = "total_interceptions", nullable = false)
    @Builder.Default
    private Integer totalInterceptions = 0;

    @Column(name = "total_pass_yards", nullable = false)
    @Builder.Default
    private Integer totalPassYards = 0;

    @Column(name = "total_pass_attempts", nullable = false)
    @Builder.Default
    private Integer totalPassAttempts = 0;

    @Column(name = "total_pass_completions", nullable = false)
    @Builder.Default
    private Integer totalPassCompletions = 0;

    @Column(name = "total_sacks", nullable = false)
    @Builder.Default
    private Integer totalSacks = 0;

    @Transient
    public String getFullName() {
        return firstName + " " + lastName;
    }

    /**
     * Required-field check for the Premium card tier unlock and the player
     * dashboard checklist. Mirrors the frontend helper at
     * {@code frontend/src/lib/profileCompleteness.ts} — keep the two lists
     * in sync.
     */
    @Transient
    public boolean isProfileComplete() {
        return notBlank(firstName)
                && notBlank(lastName)
                && notBlank(position)
                && notBlank(height)
                && notBlank(weight)
                && notBlank(city)
                && notBlank(provinceState)
                && number != null
                && notBlank(dob)
                && notBlank(gender)
                && notBlank(bio)
                && preferredDivision != null;
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    // --- Bidirectional relationship helpers (issue #243) -------------------
    // Lombok's @Setter generates a setter that only updates the owning FK on
    // this side; the inverse Team.players collection stays stale inside the
    // current persistence session. Prefer these helpers to keep both ends in
    // sync for in-memory traversal, validators, and listeners.

    /**
     * Assigns this player to the given team, keeping both sides of the
     * bidirectional relationship in sync.
     *
     * <p>If the player was on a different team, they are removed from that
     * team's roster first. Passing {@code null} is equivalent to
     * {@link #removeFromTeam()}.
     */
    public void assignToTeam(Team team) {
        if (this.team == team) {
            // Already on this team — ensure the inverse collection is in sync
            // (handles cases where the FK was set via the Lombok setter).
            if (team != null && !team.getPlayers().contains(this)) {
                team.getPlayers().add(this);
            }
            return;
        }
        if (this.team != null) {
            this.team.getPlayers().remove(this);
        }
        this.team = team;
        if (team != null && !team.getPlayers().contains(this)) {
            team.getPlayers().add(this);
        }
    }

    /**
     * Removes this player from their current team, keeping both sides of the
     * bidirectional relationship in sync. No-op if the player has no team.
     */
    public void removeFromTeam() {
        if (this.team == null) {
            return;
        }
        this.team.getPlayers().remove(this);
        this.team = null;
    }

    /**
     * Release this player from their current team.
     *
     * <p>Encapsulates the full state transition: clears team/position/number, resets
     * status to FREE_AGENT, and closes any offer visibility. Centralizing the transition
     * here ensures every release path touches exactly the same fields — prior to this,
     * the rules were spread across {@code PlayerService.releasePlayer} as a sequence
     * of setter calls, where forgetting any one field would silently leak team-specific
     * state onto a free-agent player.
     *
     * @throws IllegalStateException if the player is not currently on a team
     */
    public void release() {
        if (this.team == null) {
            throw new IllegalStateException("Player is not on any team");
        }
        this.team = null;
        this.status = "FREE_AGENT";
        this.teamPosition = null;
        this.number = null;
        this.openToOffers = false;
        this.freeAgentVisible = false;
    }
}
