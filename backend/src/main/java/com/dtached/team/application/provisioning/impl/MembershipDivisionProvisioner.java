package com.dtached.team.application.provisioning.impl;

import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.application.provisioning.DivisionProvisioner;
import com.dtached.team.application.service.TeamDivisionAssignmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import com.dtached.team.application.provisioning.impl.TeamProvisioningCore;

/**
 * Default {@link DivisionProvisioner} backed by
 * {@link TeamDivisionAssignmentService#createDivision(Long, String, String)}.
 *
 * <p>This is deliberately a thin adapter — the real logic (invite-code
 * generation, tag stamping, persistence) lives in {@code TeamDivisionAssignmentService}
 * and is already exercised by that service's tests. The adapter's job is
 * only to narrow the public contract seen by {@code TeamProvisioningCore}
 * down to a single method.
 */
@Component
@RequiredArgsConstructor
public class MembershipDivisionProvisioner implements DivisionProvisioner {

    private final TeamDivisionAssignmentService teamDivisionAssignmentService;

    @Override
    public TeamDivision createDefault(Long teamId, String name) {
        return teamDivisionAssignmentService.createDivision(teamId, name, null);
    }
}
