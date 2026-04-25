package com.dtached.event.api.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Single-stat record payload for {@code POST /api/games/{gameId}/stats}.
 * References issue #746 — Tournament v2 E.2.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordPlayerStatRequest {

    @NotNull(message = "playerId is required")
    private Long playerId;

    @NotNull(message = "statDefinitionId is required")
    private Long statDefinitionId;

    @Min(value = 1, message = "value must be at least 1")
    @Max(value = 99, message = "value must be under 100")
    @Builder.Default
    private Integer value = 1;

    @Size(max = 512, message = "notes must not exceed 512 characters")
    private String notes;
}
