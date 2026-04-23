package com.dtached.team.api.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/teams/{teamId}/invite}.
 *
 * <p>Replaces the legacy {@code Map<String, Object>} body. All three
 * fields are optional because the endpoint supports both email-based
 * invites (email present) and code-only invites (email absent). The
 * service validates the presence/absence combinations.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SendDirectInviteRequest {

    @Email(message = "email must be a well-formed address")
    private String email;

    @Pattern(
            regexp = "PLAYER|COACH|TEAM_MANAGER|STAFF",
            message = "targetAccountType must be one of: PLAYER, COACH, TEAM_MANAGER, STAFF"
    )
    private String targetAccountType;

    private Long divisionId;
}
