package com.dtached.registration.api.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;

import java.util.List;
import com.dtached.team.domain.entity.Team;

/**
 * Payload for a coach-owned team event registration.
 * Validated at the controller boundary via {@code @Valid} and mapped to
 * {@link com.dtached.registration.domain.value.RegistrationIntent.TeamIntent}
 * inside the controller.
 */
@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class RegisterTeamRequest {

    @NotNull(message = "Team ID is required")
    private Long teamId;

    /** Optional — TEAM-scoped package. */
    private Long packageId;

    /** Optional — event division. */
    private Long divisionId;

    /** Optional — player IDs to include on the registered roster at registration time. */
    private List<Long> assignedPlayers;

    /** Legacy pre-package slot count; kept for backward compatibility. */
    @PositiveOrZero(message = "Purchased slots cannot be negative")
    private Integer purchasedSlots;

    private String notes;
}
