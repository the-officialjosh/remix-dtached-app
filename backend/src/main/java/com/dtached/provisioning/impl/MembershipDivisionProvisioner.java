package com.dtached.provisioning.impl;

import com.dtached.model.TeamDivision;
import com.dtached.provisioning.DivisionProvisioner;
import com.dtached.service.TeamDivisionAssignmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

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
