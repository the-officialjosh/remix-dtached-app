package com.dtached.admin.api.request;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * One row in a bulk-schedule request — either a brand-new game (when {@code gameId}
 * is {@code null}) or an update to an existing one.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduleSlotInput {
    /** Existing game id when updating; {@code null} for create. */
    private Long gameId;

    @NotNull(message = "fieldId is required")
    private Long fieldId;

    @NotNull(message = "startTime is required")
    private String startTime;

    /** Slot length in minutes; falls back to the request-level default or 60. */
    private Integer durationMinutes;

    @NotNull(message = "homeTeamId is required")
    private Long homeTeamId;

    @NotNull(message = "awayTeamId is required")
    private Long awayTeamId;

    private Long divisionId;

    private String type;
}
