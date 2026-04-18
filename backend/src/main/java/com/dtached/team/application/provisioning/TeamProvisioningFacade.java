package com.dtached.team.application.provisioning;

import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.domain.event.TeamProvisioned;
/**
 * Single public entry point for provisioning a new team with its head coach.
 *
 * <p>Collapses the previous {@link com.dtached.team.application.service.TeamOnboardingService}
 * surface (8 synchronous collaborators) into one command / one result. The
 * caller no longer knows whether a welcome email is sent, an audit row is
 * written, or an in-app notification is created — those are now observational
 * concerns owned by the listeners in
 * {@code com.dtached.shared.domain.event.listener} (shipped in RFC B1 / #328).
 *
 * <p><b>Contract</b>
 * <ul>
 *   <li>One transaction persists the team + coach user + head-coach staff
 *       row + default division (the constitutive aggregate).</li>
 *   <li>A {@link com.dtached.team.domain.event.TeamProvisioned} event is published
 *       <i>inside</i> the transaction. In-transaction listeners (audit) run
 *       synchronously; {@code AFTER_COMMIT} listeners (email, in-app
 *       notification) run only when the commit succeeds.</li>
 *   <li>On failure the whole aggregate rolls back. Observational side
 *       effects (email, notification) therefore never fire for a team that
 *       doesn't exist.</li>
 * </ul>
 *
 * <p><b>Extending</b> — a new downstream concern (Slack webhook, CRM sync,
 * etc.) is a new listener on {@code TeamProvisioned}; this facade does not
 * change.
 *
 * @see TeamProvisioningCommand
 * @see ProvisionedTeam
 * @see com.dtached.team.domain.event.TeamProvisioned
 */
public interface TeamProvisioningFacade {

    /**
     * Provision a new team with its head-coach user and a default division.
     *
     * @param command aggregate of team details, coach details, and the
     *                provisioning context (source, admin, correlation id)
     * @return the persisted aggregate identifiers and (for new users) the
     *         one-time temporary password surfaced to the admin
     * @throws IllegalArgumentException if the supplied team name is a
     *         duplicate or any required field is missing
     */
    ProvisionedTeam provision(TeamProvisioningCommand command);
}
