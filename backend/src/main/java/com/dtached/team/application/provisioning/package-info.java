/**
 * RFC B2 — team-provisioning facade.
 *
 * <p>Single public entry point:
 * {@link com.dtached.team.application.provisioning.TeamProvisioningFacade#provision(com.dtached.team.application.provisioning.TeamProvisioningCommand)}.
 *
 * <h2>Shape</h2>
 * <ul>
 *   <li>{@link com.dtached.team.application.provisioning.TeamProvisioningFacade} — public interface</li>
 *   <li>{@link com.dtached.team.application.provisioning.impl.DefaultTeamProvisioningFacade} —
 *       composes the transactional core with event publication</li>
 *   <li>{@code TeamProvisioningCore} (package-private in {@code .impl}) —
 *       the 5-collaborator {@code @Transactional} core: {@code TeamRepository},
 *       {@code UserRepository}, {@code TeamStaffRepository},
 *       {@code PasswordEncoder}, {@link com.dtached.team.application.provisioning.DivisionProvisioner}</li>
 *   <li>Value records — {@link com.dtached.team.application.provisioning.TeamDetails},
 *       {@link com.dtached.team.application.provisioning.CoachDetails},
 *       {@link com.dtached.team.application.provisioning.ProvisioningContext},
 *       {@link com.dtached.team.application.provisioning.TeamProvisioningCommand},
 *       {@link com.dtached.team.application.provisioning.ProvisionedTeam}</li>
 * </ul>
 *
 * <h2>What happens on {@code provision}</h2>
 * <ol>
 *   <li><b>Inside the transaction</b> — team row persisted, coach user resolved
 *       (created or promoted), head-coach staff link persisted, default
 *       division created, {@link com.dtached.team.domain.event.TeamProvisioned} event
 *       published.</li>
 *   <li><b>In-transaction listener</b> — {@code TeamAuditListener} writes the
 *       audit row. A failure rolls everything back.</li>
 *   <li><b>AFTER_COMMIT async listeners</b> — {@code TeamEmailListener} sends
 *       the coach welcome email; {@code TeamNotificationListener} creates the
 *       in-app notification. Both run on the {@code notificationExecutor} and
 *       must never propagate back into the publisher thread.</li>
 * </ol>
 *
 * <h2>Why the split is drawn here</h2>
 * <ul>
 *   <li><b>Inside the transaction</b> — things that must atomically coexist with
 *       a team row: the coach user, the HEAD_COACH link, the default division.
 *       Logging in to a team with no division is a broken UX.</li>
 *   <li><b>Via events</b> — things that describe provisioning having happened:
 *       the audit trail, the welcome email, the in-app badge. None of them
 *       should be able to fail a team creation (a Postmark outage can't
 *       delete a real team).</li>
 * </ul>
 *
 * <h2>Extending</h2>
 * Add a new listener on {@link com.dtached.team.domain.event.TeamProvisioned} —
 * the facade and core do not change. Naming convention:
 * {@code Team{Subsystem}Listener}.
 *
 * @see com.dtached.shared.domain.event
 */
package com.dtached.team.application.provisioning;

import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;