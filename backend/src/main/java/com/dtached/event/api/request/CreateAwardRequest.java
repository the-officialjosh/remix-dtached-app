package com.dtached.event.api.request;

import com.dtached.event.domain.enums.AwardType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Payload for {@code POST /api/admin/events/{eventId}/awards} (E.10 / #835).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateAwardRequest {

    @NotNull(message = "awardType is required")
    private AwardType awardType;

    @NotNull(message = "playerId is required")
    private Long playerId;

    /** Required when awardType.requiresGame() — validated in service. */
    private Long gameId;

    private Long divisionId;

    @Size(max = 512, message = "notes must not exceed 512 characters")
    private String notes;
}
