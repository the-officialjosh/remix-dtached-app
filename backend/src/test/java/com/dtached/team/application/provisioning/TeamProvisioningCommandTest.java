package com.dtached.team.application.provisioning;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.ProvisioningContext;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;

class TeamProvisioningCommandTest {

    private static final TeamDetails TEAM = new TeamDetails("Lions", null, null, "7v7");
    private static final CoachDetails COACH = new CoachDetails("c@x.com", "A", "B");
    private static final ProvisioningContext CTX = ProvisioningContext.adminDirect(null, null);

    @Test
    void rejectsNullTeam() {
        assertThatThrownBy(() -> new TeamProvisioningCommand(null, COACH, CTX))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("team");
    }

    @Test
    void rejectsNullCoach() {
        assertThatThrownBy(() -> new TeamProvisioningCommand(TEAM, null, CTX))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("coach");
    }

    @Test
    void rejectsNullContext() {
        assertThatThrownBy(() -> new TeamProvisioningCommand(TEAM, COACH, null))
                .isInstanceOf(NullPointerException.class).hasMessageContaining("context");
    }
}
