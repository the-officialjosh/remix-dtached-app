package com.dtached.provisioning.impl;

import com.dtached.events.TeamProvisioned;
import com.dtached.provisioning.ProvisionedTeam;
import com.dtached.provisioning.TeamProvisioningCommand;
import com.dtached.provisioning.TeamProvisioningFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default {@link TeamProvisioningFacade} — composes the transactional
 * {@link TeamProvisioningCore} with domain-event publication.
 *
 * <p>The method is annotated {@code @Transactional} so the
 * {@link TeamProvisioned} event is published <i>inside</i> the same
 * transaction as the core writes. This is required for
 * {@code @TransactionalEventListener(phase = AFTER_COMMIT)} to fire:
 * without an active transaction those listeners never run, which would
 * silently drop the welcome email and in-app notification. (See
 * {@code TeamEmailListener} and {@code TeamNotificationListener} from
 * RFC B1 / #328.)
 *
 * <p>Audit is handled by a plain {@code @EventListener} in
 * {@code TeamAuditListener} — it runs synchronously as part of this
 * transaction, so an audit failure rolls the team creation back.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DefaultTeamProvisioningFacade implements TeamProvisioningFacade {

    private final TeamProvisioningCore core;
    private final ApplicationEventPublisher events;

    @Override
    @Transactional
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
