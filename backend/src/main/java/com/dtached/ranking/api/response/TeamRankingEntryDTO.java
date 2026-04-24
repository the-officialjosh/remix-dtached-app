package com.dtached.ranking.api.response;

import lombok.*;

/**
 * One ranked team in a {@link com.dtached.ranking.domain.entity.RankingSnapshot},
 * already joined to the team table for public display.
 *
 * <p>Returned by {@code /api/public/rankings/teams}. Free of PII; team name,
 * logo and slug are already public on the team page.
 *
 * <p>References issue #750 — Tournament v2 F.2.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TeamRankingEntryDTO {
    private Long entryId;
    private Integer rank;
    private java.math.BigDecimal score;
    private Long teamId;
    private String teamName;
    private String teamSlug;
    private String teamLogoUrl;
    private String city;
    private String provinceState;
    /** Structured factor breakdown (see {@link RankingExplanation}). */
    private RankingExplanation explanation;
}
