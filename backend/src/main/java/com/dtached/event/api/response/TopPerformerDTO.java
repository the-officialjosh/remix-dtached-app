package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Single player + the recognitions they hold for an event — the union of
 * statistical leaderboard appearances ({@code STAT_LEADER}) and manually
 * granted awards ({@code AWARD}). Sorted highest "weight" first by the
 * service so consumers can render directly.
 *
 * <p>References issue #862 — Tournament v2 E.12.
 */
@Data
@Builder
public class TopPerformerDTO {
    private Long playerId;
    private String playerName;
    private Long teamId;
    private String teamName;
    private String imageUrl;
    /** Sum of weights across recognitions — used to rank performers. */
    private int score;
    private List<Recognition> recognitions;

    @Data
    @Builder
    public static class Recognition {
        /** {@code STAT_LEADER} or {@code AWARD}. */
        private String kind;
        /** Stat code (for STAT_LEADER) or AwardType.name() (for AWARD). */
        private String code;
        /** Display label — stat label, or AwardType.label. */
        private String label;
        /** Rank within the leaderboard (STAT_LEADER only). */
        private Integer rank;
        /** Aggregate value (STAT_LEADER only). */
        private Long value;
    }
}
