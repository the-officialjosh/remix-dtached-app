package com.dtached.team.application.provisioning.impl;

import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.ProvisioningContext;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.dtached.team.application.provisioning.impl.DefaultTeamProvisioningFacade;
import com.dtached.team.application.provisioning.impl.TeamProvisioningCore;

/**
 * The facade has exactly two collaborators: the transactional core and the
 * event publisher. All observational side effects (email, notification,
 * audit) run in listeners on the published {@link TeamProvisioned} event.
 */
@ExtendWith(MockitoExtension.class)
class DefaultTeamProvisioningFacadeTest {

    @Mock private TeamProvisioningCore core;
    @Mock private ApplicationEventPublisher events;
    @InjectMocks private DefaultTeamProvisioningFacade facade;

    @Test
    void provision_delegatesToCoreAndPublishesEvent() {
        TeamProvisioningCommand cmd = command("Lions", "Montreal", "coach@test.com");
        ProvisionedTeam persisted = new ProvisionedTeam(
                100L, "Lions", "DTX-ABC123",
                200L, 300L, "LION-P-0001",
                "coach@test.com", "tempPw123", true);
        when(core.persist(cmd)).thenReturn(persisted);

        ProvisionedTeam result = facade.provision(cmd);

        assertThat(result).isSameAs(persisted);

        ArgumentCaptor<TeamProvisioned> captor = ArgumentCaptor.forClass(TeamProvisioned.class);
        verify(events).publishEvent(captor.capture());
        TeamProvisioned event = captor.getValue();
        assertThat(event.teamId()).isEqualTo(100L);
        assertThat(event.teamName()).isEqualTo("Lions");
        assertThat(event.teamTag()).isEqualTo("DTX-ABC123");
        assertThat(event.city()).isEqualTo("Montreal");
        assertThat(event.coachUserId()).isEqualTo(200L);
        assertThat(event.coachEmail()).isEqualTo("coach@test.com");
        assertThat(event.coachTempPassword()).isEqualTo("tempPw123");
        assertThat(event.divisionInviteCode()).isEqualTo("LION-P-0001");
        assertThat(event.eventId()).isNotNull();
        assertThat(event.occurredAt()).isNotNull();
        assertThat(event.version()).isEqualTo(1);
        assertThat(event.isNewCoachUser()).isTrue();
    }

    @Test
    void provision_existingUserPublishesEventWithoutTempPassword() {
        TeamProvisioningCommand cmd = command("Eagles", null, "existing@test.com");
        ProvisionedTeam persisted = new ProvisionedTeam(
                110L, "Eagles", "DTX-XYZ",
                5L, 6L, "EAGL-P-0001",
                "existing@test.com", null, false);
        when(core.persist(cmd)).thenReturn(persisted);

        facade.provision(cmd);

        ArgumentCaptor<TeamProvisioned> captor = ArgumentCaptor.forClass(TeamProvisioned.class);
        verify(events).publishEvent(captor.capture());
        assertThat(captor.getValue().coachTempPassword()).isNull();
        assertThat(captor.getValue().isNewCoachUser()).isFalse();
    }

    @Test
    void provision_coreThrows_eventNotPublished() {
        TeamProvisioningCommand cmd = command("Boom", null, "c@test.com");
        when(core.persist(cmd)).thenThrow(new IllegalArgumentException("duplicate"));

        try {
            facade.provision(cmd);
        } catch (IllegalArgumentException expected) {
            // expected
        }

        // Event is only published after the core returns successfully.
        verify(events, org.mockito.Mockito.never()).publishEvent(any());
    }

    private static TeamProvisioningCommand command(String teamName, String city, String email) {
        TeamDetails team = new TeamDetails(teamName, city, null, "7v7");
        CoachDetails coach = new CoachDetails(email, "A", "B");
        ProvisioningContext ctx = ProvisioningContext.adminDirect(null, null);
        return new TeamProvisioningCommand(team, coach, ctx);
    }
}
