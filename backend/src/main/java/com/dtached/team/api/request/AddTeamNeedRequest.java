package com.dtached.team.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/teams/{teamId}/needs}.
 *
 * <p>Replaces the legacy {@code Map<String, Object>} body with typed
 * fields. Count defaults to 1 if omitted (matching the old handler's
 * {@code body.containsKey("count") ? (int) body.get("count") : 1}).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddTeamNeedRequest {

    @NotBlank(message = "position is required")
    @Size(max = 10, message = "position must be 10 characters or fewer")
    private String position;

    @Positive(message = "count must be positive")
    private Integer count;
}
