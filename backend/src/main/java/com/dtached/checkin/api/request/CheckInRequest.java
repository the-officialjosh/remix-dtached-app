package com.dtached.checkin.api.request;

import com.dtached.checkin.domain.entity.CheckInStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/events/{eventId}/check-in} (issue #855).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckInRequest {

    @NotNull(message = "playerId is required")
    private Long playerId;

    @NotNull(message = "teamId is required")
    private Long teamId;

    @NotNull(message = "divisionId is required")
    private Long divisionId;

    @Builder.Default
    private CheckInStatus status = CheckInStatus.PENDING;

    @Size(max = 1000, message = "notes must be 1000 characters or fewer")
    private String notes;
}
