package com.dtached.player.api.response;

import com.dtached.shared.domain.enums.Division;
import lombok.*;

import java.util.List;

@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class PlayerDTO {
    private Long id;
    private String name;
    private String firstName;
    private String lastName;
    private String teamName;
    /**
     * Owning team id (#977). The admin player editor needs this to resend the
     * player's team on save — without it the team dropdown defaults to "none"
     * and saving silently released the player from their team.
     */
    private Long teamId;
    private Integer number;
    private String position;
    private String teamPosition;
    /**
     * Canonical player avatar URL (1:1 headshot), resolved server-side via
     * {@code PlayerMapper} with the precedence:
     * <ol>
     *   <li>{@code Player.photoUrl}</li>
     *   <li>{@code Player.user.photoUrl} (linked user avatar)</li>
     * </ol>
     */
    private String photoUrl;

    /**
     * Action-shot photo for the 3D player card (issue #933). Distinct
     * from {@link #photoUrl} — the card uses a taller aspect (~2.5:3.5)
     * so the same image rarely works for both. May be null; the card
     * client falls back to {@link #photoUrl} in that case.
     */
    private String cardPhotoUrl;
    private String height;
    private String weight;
    private String city;
    private String provinceState;
    private String instagram;
    private String dob;
    private String gender;
    private String linkedUserId;
    private Integer isVerified;
    private String pendingTeamName;
    private String pendingCategory;
    private Integer jerseyConfirmed;
    private String playerTag;
    /**
     * Display-only HMAC of {@code id} — rendered as the card's visible
     * "SERIAL". Safe to screenshot or ship in an export video; unlike
     * {@link #playerTag} it can't be used for {@code /api/teams/join-by-tag}.
     */
    private String cardSerial;
    private String videoUrl;
    private String divisionName;
    /**
     * Every division this player holds an ACTIVE assignment to (#962). A player can
     * legitimately sit in more than one (e.g. invited/approved into a second division
     * without the first being deactivated), so consumers that filter a roster by
     * division MUST match against this set — not the single {@link #divisionName},
     * which is just the first entry and was previously derived from an arbitrary,
     * unordered {@code get(0)}.
     */
    private List<String> divisionNames;
    private String waiverStatus;
    private Boolean freeAgentVisible;
    private Integer activeCardTier;
    private Integer maxUnlockedCardTier;
    private String bio;
    private Division preferredDivision;
    private String teamLogoUrl;
    private Integer totalGames;

    // Admin-entered season stat totals (#976). Auto-mapped from the matching
    // Player fields by MapStruct; surfaced on the player cards / profile.
    private Integer totalYards;
    private Integer totalCatches;
    private Integer totalTouchdowns;
    private Integer totalInterceptions;
    private Integer totalPassYards;
    private Integer totalPassAttempts;
    private Integer totalPassCompletions;
    private Integer totalSacks;
}
