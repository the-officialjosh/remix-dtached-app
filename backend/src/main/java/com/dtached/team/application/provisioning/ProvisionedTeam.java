package com.dtached.team.application.provisioning;

import com.dtached.team.api.response.OnboardingResultDTO;

import java.util.Objects;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;

/**
 * Result returned by {@link TeamProvisioningFacade#provision(TeamProvisioningCommand)}.
 *
 * <p>Carries just enough to let a controller render its response DTO:
 * database ids for the newly-created team / coach / default division, the
 * team tag needed for invites, the player invite code for quick-copy in
 * admin UIs, and (when a brand-new user account was created) the temporary
 * password surfaced to the operator exactly once.
 *
 * <p>For existing users (who are only being <i>linked</i> to a new team),
 * {@link #coachTempPassword()} is {@code null} — the caller must preserve
 * that semantic when mapping to a response DTO so the UI does not claim a
 * password was generated.
 *
 * @param teamId              database id of the newly persisted team
 * @param teamName            display name copied from input (convenience for callers)
 * @param teamTag             generated short tag (e.g. {@code DTX-ABCDEF})
 * @param coachUserId         database id of the head-coach user (new or existing)
 * @param defaultDivisionId   database id of the auto-created {@code Elite} division
 * @param divisionInviteCode  player invite code for the default division
 * @param coachEmail          normalised login email of the head coach (lowercased, trimmed)
 * @param coachTempPassword   plaintext temporary password; {@code null} when an existing
 *                            account was linked instead of a fresh account created
 * @param newCoachUserCreated {@code true} when a fresh user row was persisted
 */
public record ProvisionedTeam(
        Long teamId,
        String teamName,
        String teamTag,
        Long coachUserId,
        Long defaultDivisionId,
        String divisionInviteCode,
        String coachEmail,
        String coachTempPassword,
        boolean newCoachUserCreated
) {

    public ProvisionedTeam {
        Objects.requireNonNull(teamId, "teamId");
        Objects.requireNonNull(teamName, "teamName");
        Objects.requireNonNull(teamTag, "teamTag");
        Objects.requireNonNull(coachUserId, "coachUserId");
        Objects.requireNonNull(defaultDivisionId, "defaultDivisionId");
        Objects.requireNonNull(divisionInviteCode, "divisionInviteCode");
        Objects.requireNonNull(coachEmail, "coachEmail");
        // Invariant: a freshly-created coach MUST ship back the plaintext temp
        // password — it is the only moment it will ever exist outside the hash.
        if (newCoachUserCreated && coachTempPassword == null) {
            throw new IllegalArgumentException(
                    "coachTempPassword is required when newCoachUserCreated is true");
        }
    }

    /** Map back to the legacy {@link OnboardingResultDTO} shape used by admin endpoints. */
    public OnboardingResultDTO toLegacyResult() {
        return OnboardingResultDTO.builder()
                .teamId(teamId)
                .teamName(teamName)
                .teamTag(teamTag)
                .divisionInviteCode(divisionInviteCode)
                .coachEmail(coachEmail)
                .coachTempPassword(coachTempPassword)
                .build();
    }
}
