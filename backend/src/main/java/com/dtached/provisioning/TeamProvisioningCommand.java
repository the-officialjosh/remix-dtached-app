package com.dtached.provisioning;

import java.util.Objects;

/**
 * Input to {@link TeamProvisioningFacade#provision(TeamProvisioningCommand)}.
 *
 * <p>Three orthogonal concerns, three peer records:
 * <ul>
 *   <li>{@link TeamDetails} — what team to create.</li>
 *   <li>{@link CoachDetails} — who to link as head coach.</li>
 *   <li>{@link ProvisioningContext} — why / who triggered the call, correlation
 *       identifiers, and optional idempotency key.</li>
 * </ul>
 *
 * <p>Callers build the command via the factories on each peer record rather
 * than hand-assembling — this keeps the admin-direct, coach-application-approval
 * and public-onboarding paths declarative and future-proof (a new
 * {@link ProvisioningContext.Source} is a compile-time surface).
 */
public record TeamProvisioningCommand(
        TeamDetails team,
        CoachDetails coach,
        ProvisioningContext context
) {

    public TeamProvisioningCommand {
        Objects.requireNonNull(team, "team");
        Objects.requireNonNull(coach, "coach");
        Objects.requireNonNull(context, "context");
    }
}
