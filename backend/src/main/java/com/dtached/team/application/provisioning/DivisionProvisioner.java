package com.dtached.team.application.provisioning;

import com.dtached.team.domain.entity.TeamDivision;

/**
 * Port for creating a team's default division during provisioning.
 *
 * <p>Introducing this thin interface lets {@code TeamProvisioningCore} depend
 * on a tightly-scoped collaborator rather than the wide {@code MembershipService}
 * (which also owns player/coach scope management). Tests can stub this with
 * one line, and swapping in a different division-creation strategy (e.g. a
 * seeded set of age-grade divisions) is a single-file change.
 *
 * <p><b>Why not an event.</b> A team without a default division is invalid —
 * the first thing a coach sees when they log in is the divisions tab, and an
 * empty one is a broken UX. The division creation must be inside the same
 * transaction as the team row, not an after-commit side effect.
 */
public interface DivisionProvisioner {

    /**
     * Create the default division for a freshly-provisioned team.
     *
     * @param teamId     database id of the team just persisted
     * @param name       division display name (typically {@code "Elite"})
     * @return the persisted division, with generated invite codes populated
     */
    TeamDivision createDefault(Long teamId, String name);
}
