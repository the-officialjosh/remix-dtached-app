package com.dtached.event.api.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload for {@code POST /api/events/{eventId}/games/{gameId}/score-correction}
 * (plan C.11 / #805). The request is always idempotent — the client generates
 * a fresh key per user-initiated correction and retries with the same key are
 * guaranteed not to double-apply. Reason is mandatory so the audit trail is
 * always meaningful. playId is optional because not every correction is
 * pinned to a single prior play (e.g. reconciling a miscounted running total).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScoreCorrectionRequest {

    private Long playId;

    @NotNull(message = "newHomeScore is required")
    @Min(value = 0, message = "newHomeScore cannot be negative")
    @Max(value = 999, message = "newHomeScore out of range")
    private Integer newHomeScore;

    @NotNull(message = "newAwayScore is required")
    @Min(value = 0, message = "newAwayScore cannot be negative")
    @Max(value = 999, message = "newAwayScore out of range")
    private Integer newAwayScore;

    @NotBlank(message = "reason is required")
    @Size(max = 500, message = "reason is too long")
    private String reason;

    @NotBlank(message = "idempotencyKey is required")
    @Size(max = 100, message = "idempotencyKey is too long")
    private String idempotencyKey;
}
