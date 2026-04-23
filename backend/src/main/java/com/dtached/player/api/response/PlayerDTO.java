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
     * Canonical player avatar URL, resolved server-side via
     * {@code PlayerMapper} with the precedence:
     * <ol>
     *   <li>{@code Player.photoUrl}</li>
     *   <li>{@code Player.user.photoUrl} (linked user avatar)</li>
     * </ol>
     *
     * <p>Post-contract of #688 / #694: the legacy {@code photo} and
     * {@code playerPhotoUrl} duplicate-value fields have been removed;
     * the {@code player_photo_url} column has been dropped from the DB.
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
