package com.dtached.team.application.provisioning;

import com.dtached.team.api.response.TeamOnboardingDTO;
import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.team.domain.entity.TeamOnboardingRequest;

import java.util.Objects;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;

/**
 * Coach-side inputs for {@link TeamProvisioningFacade#provision(TeamProvisioningCommand)}.
 *
 * <p>The facade normalises {@link #email()} to lowercase at construction time so
 * downstream callers (event listeners, repositories) never see mixed-case
 * variants. First / last name are optional; when missing, the core uses
 * {@code "Coach"} as a reasonable placeholder.
 *
 * @param email     login email (lowercased, trimmed)
 * @param firstName given name (nullable — defaulted to {@code "Coach"} when blank)
 * @param lastName  family name (nullable)
 */
public record CoachDetails(
        String email,
        String firstName,
        String lastName
) {

    /** Fallback used when no first name is supplied by the caller. */
    public static final String DEFAULT_FIRST_NAME = "Coach";

    public CoachDetails {
        Objects.requireNonNull(email, "email");
        if (email.isBlank()) {
            throw new IllegalArgumentException("Coach email is required");
        }
        email = email.toLowerCase().trim();
    }

    /** Build from the admin-direct onboarding DTO (POST /api/admin/teams/onboard). */
    public static CoachDetails fromAdminDto(TeamOnboardingDTO dto) {
        Objects.requireNonNull(dto, "dto");
        String[] split = splitFullName(dto.getCoachName());
        return new CoachDetails(
                requireEmail(dto.getCoachEmail()),
                split[0],
                split[1]);
    }

    /** Build from an approved coach application. */
    public static CoachDetails fromApplication(CoachApplication app) {
        Objects.requireNonNull(app, "app");
        String[] split = splitFullName(app.getFullName());
        return new CoachDetails(
                requireEmail(app.getEmail()),
                split[0],
                split[1]);
    }

    /** Build from a public team onboarding request. */
    public static CoachDetails fromOnboardingRequest(TeamOnboardingRequest req) {
        Objects.requireNonNull(req, "req");
        return new CoachDetails(
                requireEmail(req.getCoachEmail()),
                blankToNull(req.getCoachFirstName()),
                blankToNull(req.getCoachLastName()));
    }

    /** First name or {@link #DEFAULT_FIRST_NAME} when blank. */
    public String firstNameOrDefault() {
        return (firstName == null || firstName.isBlank()) ? DEFAULT_FIRST_NAME : firstName;
    }

    /** Last name or empty string when blank — matches current User column semantics. */
    public String lastNameOrEmpty() {
        return (lastName == null) ? "" : lastName;
    }

    private static String requireEmail(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Coach email is required");
        }
        return raw;
    }

    private static String[] splitFullName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return new String[]{null, null};
        }
        String[] parts = fullName.trim().split("\\s+", 2);
        return new String[]{parts[0], parts.length > 1 ? parts[1] : null};
    }

    private static String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
