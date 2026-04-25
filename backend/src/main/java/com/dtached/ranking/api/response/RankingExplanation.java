package com.dtached.ranking.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.util.List;

/**
 * Structured "why is this subject ranked here" payload stored in
 * {@code ranking_entry.explanation_json} and surfaced to the public ranking
 * pages. Plan F.5 (issue #764) — every entry must carry a human-readable
 * summary plus the weighted factors that produced its score so the result
 * is auditable, not a black-box number.
 *
 * <p>Two render forms live in the JSON: the {@code summary} is a one-line
 * sentence ("12 pts, 4-1-0, +47 PD") rendered inline next to the rank,
 * and {@code factors} is a list of (name, weight, value, contribution) rows
 * shown when the user expands the entry.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RankingExplanation {

    /** One-line human summary, always populated. */
    private String summary;

    /** Per-factor breakdown — empty list when no factors are tracked. */
    @Builder.Default
    private List<Factor> factors = List.of();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Factor {
        /** Factor identifier — e.g. {@code WINS}, {@code POINT_DIFF}, {@code STAT_TOTAL}. */
        private String name;
        /** Display label shown in the UI (i18n done client-side via t() with fallback to label). */
        private String label;
        /** Weight applied to this factor when computing the score. */
        private java.math.BigDecimal weight;
        /** Raw factor value before weighting. */
        private java.math.BigDecimal value;
        /** {@code weight * value} — what this factor contributed to the final score. */
        private java.math.BigDecimal contribution;
    }
}
