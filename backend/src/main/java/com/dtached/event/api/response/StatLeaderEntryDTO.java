package com.dtached.event.api.response;

import lombok.*;

/**
 * Single leaderboard entry: one player's total for a specific stat within an
 * event. Rank is position within the stat's leaderboard (1 = top).
 *
 * <p>References issue #781 — Tournament v2 E.8.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StatLeaderEntryDTO {
    private Integer rank;
    private Long playerId;
    private String playerName;
    private String playerSlug;
    private String photoUrl;
    private Long teamId;
    private String teamName;
    private Long total;
}
