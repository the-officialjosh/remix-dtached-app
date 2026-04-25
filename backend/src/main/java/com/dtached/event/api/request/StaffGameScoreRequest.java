package com.dtached.event.api.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload for {@code POST /api/staff/games/{id}/score} (plan C.2 / #739).
 * Scores are required — everything else is optional. Status, when present,
 * is routed through {@link com.dtached.event.application.service.GameStatusTransitionService}
 * so illegal transitions (e.g. FINAL → LIVE) are rejected.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffGameScoreRequest {

    @NotNull(message = "homeScore is required")
    @Min(value = 0, message = "homeScore cannot be negative")
    @Max(value = 999, message = "homeScore out of range")
    private Integer homeScore;

    @NotNull(message = "awayScore is required")
    @Min(value = 0, message = "awayScore cannot be negative")
    @Max(value = 999, message = "awayScore out of range")
    private Integer awayScore;

    @Min(value = 1, message = "period must be ≥ 1")
    @Max(value = 9, message = "period out of range")
    private Integer period;

    @Min(value = 0, message = "clockSeconds cannot be negative")
    @Max(value = 7200, message = "clockSeconds out of range")
    private Integer clockSeconds;

    /**
     * Optional possession toggle (plan C.6 / #762). Must match the game's
     * home or away team id — service layer rejects anything else with 400.
     */
    private Long possessionTeamId;

    @Pattern(regexp = "SCHEDULED|LIVE|HALFTIME|FINAL|POSTPONED|CANCELLED|FORFEIT|NO_CONTEST",
            message = "status must be a valid GameStatus")
    private String status;

    @Size(max = 255, message = "reason is too long")
    private String reason;
}
