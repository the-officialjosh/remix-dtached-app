package com.dtached.team.application.provisioning.impl;

import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.dtached.team.application.provisioning.impl.TeamProvisioningCore;

/**
 * Default {@link TeamProvisioningFacade} — composes the transactional
 * {@link TeamProvisioningCore} with domain-event publication.
 *
 * <p>The method is annotated {@code @Transactional(propagation =
 * REQUIRES_NEW)} so the {@link TeamProvisioned} event is published
 * <i>inside</i> an inner transaction distinct from any caller's transaction.
 * This is required for two reasons:
 *
 * <ol>
 *   <li><b>Listener phase semantics.</b>
 *       {@code @TransactionalEventListener(phase = AFTER_COMMIT)} listeners
 *       only fire when a transaction is active at publication time; without
 *       a tx they never run, silently dropping the welcome email and in-app
 *       notification. (See {@code TeamEmailListener} and
 *       {@code TeamNotificationListener} from RFC B1 / #328.)</li>
 *   <li><b>Rollback-only isolation (issue #370).</b> Callers like
 *       {@code CoachApplicationService.approveAndProvision} also open a
 *       {@code @Transactional} boundary and try to <i>tolerate</i> a
 *       provisioning failure via {@code try/catch}. With the default
 *       {@code REQUIRED} propagation, an unchecked exception inside this
 *       facade marks the <i>caller's</i> transaction as rollback-only, and
 *       the commit throws {@link org.springframework.transaction.UnexpectedRollbackException}
 *       — defeating the caller's graceful fallback. {@code REQUIRES_NEW}
 *       gives us a clean inner boundary so only the facade's writes roll
 *       back; the caller's outer writes commit on their own.</li>
 * </ol>
 *
 * <p>Audit is handled by a plain {@code @EventListener} in
 * {@code TeamAuditListener} — it runs synchronously as part of this
 * inner transaction, so an audit failure rolls the team creation back.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DefaultTeamProvisioningFacade implements TeamProvisioningFacade {

    private final TeamProvisioningCore core;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ProvisionedTeam provision(TeamProvisioningCommand command) {
        ProvisionedTeam result = core.persist(command);

        events.publishEvent(TeamProvisioned.of(
                result.teamId(),
                result.teamName(),
                result.teamTag(),
                command.team().city(),
                result.coachUserId(),
                result.coachEmail(),
                result.coachTempPassword(),
                result.divisionInviteCode()));

        log.debug("Published TeamProvisioned for teamId={} correlationId={} source={}",
                result.teamId(), command.context().correlationId(), command.context().source());

        return result;
    }
}
