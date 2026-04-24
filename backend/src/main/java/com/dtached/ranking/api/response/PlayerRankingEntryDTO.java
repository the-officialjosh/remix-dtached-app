package com.dtached.ranking.api.response;

import lombok.*;

/**
 * One ranked player in a {@link com.dtached.ranking.domain.entity.RankingSnapshot},
 * already joined to the player table for public display.
 *
 * <p>Returned by {@code /api/public/rankings/players}. Fields are restricted
 * to the already-public columns — {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter}
 * handles the server-side NEVER-public field scrub, and this DTO mirrors what
 * {@code PublicPlayerPage} already exposes (name, position, jersey number,
 * team, photo, scouting slug).
 *
 * <p>References issue #755 — Tournament v2 F.3.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlayerRankingEntryDTO {
    private Long entryId;
    private Integer rank;
    private java.math.BigDecimal score;
    private Long playerId;
    private String firstName;
    private String lastName;
    private String scoutingSlug;
    private String position;
    private Integer jerseyNumber;
    private String photoUrl;
    private Long teamId;
    private String teamName;
    private String teamSlug;
    /** Structured factor breakdown (see {@link RankingExplanation}). */
    private RankingExplanation explanation;
}
