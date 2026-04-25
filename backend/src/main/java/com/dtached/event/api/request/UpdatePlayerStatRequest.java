package com.dtached.event.api.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Stat correction payload for {@code PUT /api/games/{gameId}/stats/{statId}}.
 * Carries the new value and an optional reason that lands in the
 * {@code audit_log} entry for the correction (E.6 / #770).
 *
 * <p>References issue #770 — Tournament v2 E.6.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdatePlayerStatRequest {

    @NotNull(message = "value is required")
    @Min(value = 0, message = "value must be at least 0")
    @Max(value = 99, message = "value must be under 100")
    private Integer value;

    @Size(max = 512, message = "reason must not exceed 512 characters")
    private String reason;
}
