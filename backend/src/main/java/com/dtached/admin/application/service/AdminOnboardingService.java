package com.dtached.admin.application.service;

import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.ProvisioningContext;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.dtached.team.application.provisioning.impl.DefaultTeamProvisioningFacade;
import com.dtached.team.application.service.TeamOnboardingService;
import com.dtached.team.application.service.TeamService;

/**
 * Admin-initiated onboarding-request approval flow.
 *
 * <p>Exists so the approve-and-mark sequence runs under a single transaction
 * (issue #371). Previously the controller called
 * {@link TeamProvisioningFacade#provision} and
 * {@link TeamOnboardingService#markRequestApproved} back-to-back in two
 * separate transactions — if the second call failed the caller was left with
 * a provisioned team (welcome email already dispatched via AFTER_COMMIT
 * listener) but an onboarding-request row still flagged {@code APPLIED}.
 *
 * <p>Wrapping both calls in {@code @Transactional} pushes the provisioning
 * transaction's event publication and the request status update into the same
 * commit scope. The welcome-email listener — bound to AFTER_COMMIT — only
 * fires when the outer transaction commits, so a failure on either step now
 * rolls back the whole unit and the coach never sees a welcome email for an
 * un-reconciled request.
 *
 * <p><b>Coordination note:</b> if #370 lands first and changes
 * {@code DefaultTeamProvisioningFacade.provision} to
 * {@code @Transactional(REQUIRES_NEW)}, the facade will NOT join this outer
 * transaction and its writes will commit independently. In that hybrid world
 * this service still consolidates audit and narrows the divergence window,
 * but full atomicity would require {@code REQUIRED} propagation on the
 * facade — which is incompatible with #370's goal.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminOnboardingService {

    private final TeamOnboardingService teamOnboardingService;
    private final TeamProvisioningFacade teamProvisioningFacade;
    private final TeamService teamService;

    /**
     * Approve a pending onboarding request: provision the team (with all the
     * AFTER_COMMIT fanout that comes with it) AND mark the originating
     * request row {@code APPROVED}, atomically.
     *
     * @param requestId     onboarding request to approve
     * @param callingAdmin  authenticated admin (nullable when the principal
     *                      cannot be resolved — audit attribution only)
     * @return the provisioning result (team + coach + division ids, one-time
     *         temp password for new users)
     * @throws RuntimeException       if no request exists for {@code requestId}
     * @throws IllegalStateException  if the request is not currently pending
     */
    @Transactional
    public ProvisionedTeam approveAndMark(Long requestId, User callingAdmin) {
        TeamOnboardingRequest request = teamOnboardingService.findRequestById(requestId);

        if (!"APPLIED".equals(request.getStatus())) {
            throw new IllegalStateException("Request is not pending");
        }

        TeamProvisioningCommand command = new TeamProvisioningCommand(
                TeamDetails.fromOnboardingRequest(request),
                CoachDetails.fromOnboardingRequest(request),
                ProvisioningContext.fromOnboardingRequest(requestId, callingAdmin));
        ProvisionedTeam result = teamProvisioningFacade.provision(command);

        Team team = teamService.findById(result.teamId());
        teamOnboardingService.markRequestApproved(requestId, team);

        log.info("✅ ONBOARDING REQUEST APPROVED: id={} teamId={} teamName={}",
                requestId, result.teamId(), result.teamName());
        return result;
    }
}
