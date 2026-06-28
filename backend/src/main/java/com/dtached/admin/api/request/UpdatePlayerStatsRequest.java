package com.dtached.admin.api.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/admin/stats/update} (#976).
 *
 * <p>Carries a player's flat season stat totals, entered by an admin from the
 * dashboard stat editor. The nested {@link Stats} shape mirrors the frontend
 * payload ({@code { playerId, stats: { totalYards, ... } }}). Each total is
 * optional so a partial update only overwrites the fields that are sent; a
 * {@code null} leaves the stored value unchanged.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdatePlayerStatsRequest {

    @NotNull(message = "playerId is required")
    private Long playerId;

    @Valid
    @NotNull(message = "stats is required")
    private Stats stats;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class Stats {

        @PositiveOrZero(message = "totalYards must be zero or positive")
        private Integer totalYards;

        @PositiveOrZero(message = "totalCatches must be zero or positive")
        private Integer totalCatches;

        @PositiveOrZero(message = "totalTouchdowns must be zero or positive")
        private Integer totalTouchdowns;

        @PositiveOrZero(message = "totalInterceptions must be zero or positive")
        private Integer totalInterceptions;

        @PositiveOrZero(message = "totalPassYards must be zero or positive")
        private Integer totalPassYards;

        @PositiveOrZero(message = "totalPassAttempts must be zero or positive")
        private Integer totalPassAttempts;

        @PositiveOrZero(message = "totalPassCompletions must be zero or positive")
        private Integer totalPassCompletions;

        @PositiveOrZero(message = "totalSacks must be zero or positive")
        private Integer totalSacks;
    }
}
