package com.dtached.player.api.response;

import com.dtached.shared.domain.enums.Division;
import lombok.*;

@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class PlayerDTO {
    private Long id;
    private String name;
    private String firstName;
    private String lastName;
    private String teamName;
    private Integer number;
    private String position;
    private String teamPosition;
    /**
     * Legacy avatar field — same value as {@link #photoUrl}, preserved for
     * frontend consumers that still read {@code photo}. Prefer
     * {@link #photoUrl} in new code.
     *
     * @deprecated use {@link #photoUrl} (canonical). Will be removed
     * alongside {@code playerPhotoUrl} in the contract phase of #688.
     */
    @Deprecated(since = "W3b (issue #688)", forRemoval = true)
    private String photo;
    /**
     * Canonical player avatar URL, resolved server-side via
     * {@code PlayerMapper} with the precedence:
     * <ol>
     *   <li>{@code Player.photoUrl}</li>
     *   <li>{@code Player.playerPhotoUrl} (legacy duplicate)</li>
     *   <li>{@code Player.user.photoUrl} (linked user avatar)</li>
     * </ol>
     *
     * <p>New frontend code must read this field. The legacy {@link #photo}
     * and {@link #playerPhotoUrl} fields remain populated with the same
     * resolved value for back-compat during the W3b expand window (#688).
     */
    private String photoUrl;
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
    /**
     * Legacy "premium pose" photo URL, kept for back-compat during the
     * W3b expand phase (#688). Mapper populates this with the same
     * resolved value as {@link #photoUrl} so existing consumers keep
     * working.
     *
     * @deprecated use {@link #photoUrl} (canonical). Will be removed in
     * the contract phase of #688.
     */
    @Deprecated(since = "W3b (issue #688)", forRemoval = true)
    private String playerPhotoUrl;
    private String videoUrl;
    private String divisionName;
    private String waiverStatus;
    private Boolean freeAgentVisible;
    private Integer activeCardTier;
    private Integer maxUnlockedCardTier;
    private String bio;
    private Division preferredDivision;
    private String teamLogoUrl;
    private Integer totalGames;
}
