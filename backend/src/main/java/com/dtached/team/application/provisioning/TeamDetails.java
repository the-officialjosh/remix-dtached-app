package com.dtached.team.application.provisioning;

import com.dtached.team.api.response.TeamOnboardingDTO;
import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.team.domain.entity.TeamOnboardingRequest;

import java.util.Objects;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.ProvisioningContext;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import com.dtached.team.domain.entity.Team;

/**
 * Team-side inputs for {@link TeamProvisioningFacade#provision(TeamProvisioningCommand)}.
 *
 * <p>Only the fields needed to establish the {@code Team} row + default division
 * belong here. Coach identity and provisioning metadata live on the peer records
 * {@link CoachDetails} and {@link ProvisioningContext}.
 *
 * <p>Construction is via static factories tied to specific upstream sources —
 * this keeps callers declarative and makes a new Source enumerant a compile-time
 * surface rather than a silent code change.
 *
 * @param name          display name of the team (whitespace will be trimmed)
 * @param city          city where the team plays (nullable)
 * @param provinceState province / state the team represents (nullable)
 * @param type          form factor, e.g. {@code "7v7"} (defaults to {@code "7v7"} when blank)
 */
public record TeamDetails(
        String name,
        String city,
        String provinceState,
        String type
) {

    /** Default form factor used when a caller has no explicit value. */
    public static final String DEFAULT_TYPE = "7v7";

    public TeamDetails {
        Objects.requireNonNull(name, "name");
        name = name.trim();
        if (name.isBlank()) {
            throw new IllegalArgumentException("Team name is required");
        }
    }

    /** Build from the admin-direct onboarding DTO (POST /api/admin/teams/onboard). */
    public static TeamDetails fromAdminDto(TeamOnboardingDTO dto) {
        Objects.requireNonNull(dto, "dto");
        return new TeamDetails(
                trimRequired(dto.getTeamName(), "team name"),
                trimOrNull(dto.getCity()),
                trimOrNull(dto.getProvinceState()),
                DEFAULT_TYPE);
    }

    /** Build from an approved coach application (approve-and-provision flow). */
    public static TeamDetails fromApplication(CoachApplication app) {
        Objects.requireNonNull(app, "app");
        return new TeamDetails(
                trimRequired(app.getTeamName(), "team name"),
                trimOrNull(app.getCity()),
                null,
                DEFAULT_TYPE);
    }

    /** Build from a public team onboarding request (admin approves later). */
    public static TeamDetails fromOnboardingRequest(TeamOnboardingRequest req) {
        Objects.requireNonNull(req, "req");
        return new TeamDetails(
                trimRequired(req.getTeamName(), "team name"),
                trimOrNull(req.getCity()),
                trimOrNull(req.getProvinceState()),
                DEFAULT_TYPE);
    }

    private static String trimRequired(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }

    private static String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
