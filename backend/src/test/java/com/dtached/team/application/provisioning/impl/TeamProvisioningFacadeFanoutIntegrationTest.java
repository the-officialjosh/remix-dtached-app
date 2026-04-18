package com.dtached.team.application.provisioning.impl;

import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.audit.application.listener.TeamAuditListener;
import com.dtached.notification.application.listener.TeamEmailListener;
import com.dtached.notification.application.listener.TeamNotificationListener;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamDivision;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.DivisionProvisioner;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.ProvisioningContext;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import com.dtached.notification.application.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.ResourceTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.dtached.team.application.provisioning.impl.DefaultTeamProvisioningFacade;
import com.dtached.team.application.provisioning.impl.TeamProvisioningCore;

/**
 * End-to-end verification that RFC B1's listeners on
 * {@link TeamProvisioned} still fire when the new
 * {@link TeamProvisioningFacade} is the publisher.
 *
 * <p>Real Spring context (no JPA / web) — the facade's
 * {@code @Transactional} boundary is honoured via an in-memory
 * transaction manager, which is sufficient to exercise the phase
 * semantics (in-transaction audit vs AFTER_COMMIT email / notification).
 */
@ExtendWith(SpringExtension.class)
@SpringJUnitConfig(classes = TeamProvisioningFacadeFanoutIntegrationTest.TestCtx.class)
@ActiveProfiles("test")
@RecordApplicationEvents
class TeamProvisioningFacadeFanoutIntegrationTest {

    @Autowired private TeamProvisioningFacade facade;
    @Autowired private ApplicationEvents events;

    @MockitoBean private TeamRepository teamRepository;
    @MockitoBean private UserRepository userRepository;
    @MockitoBean private TeamStaffRepository teamStaffRepository;
    @MockitoBean private DivisionProvisioner divisionProvisioner;

    @MockitoBean private AuditService auditService;
    @MockitoBean private EmailService emailService;
    @MockitoBean private NotificationService notificationService;

    @Test
    void facadePublishesTeamProvisionedEvent_whichAllRfcB1ListenersStillReceive() {
        // Arrange the core's 5 collaborators
        when(teamRepository.existsByNameIgnoreCase("Lions")).thenReturn(false);
        when(userRepository.existsByEmail("coach@test.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0); u.setId(100L); return u;
        });
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(200L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        when(divisionProvisioner.createDefault(eq(200L), eq("Elite")))
                .thenReturn(TeamDivision.builder().id(300L).name("Elite").playerInviteCode("LION-P-0001").build());

        // Act
        ProvisionedTeam result = facade.provision(new TeamProvisioningCommand(
                new TeamDetails("Lions", "Montreal", null, "7v7"),
                new CoachDetails("coach@test.com", "Alice", "Smith"),
                ProvisioningContext.adminDirect(null, null)));

        // Assert the facade's result
        assertThat(result.teamId()).isEqualTo(200L);
        assertThat(result.coachUserId()).isEqualTo(100L);
        assertThat(result.newCoachUserCreated()).isTrue();

        // Exactly one TeamProvisioned was on the bus
        assertThat(events.stream(TeamProvisioned.class)).hasSize(1);
        TeamProvisioned published = events.stream(TeamProvisioned.class).findFirst().orElseThrow();
        assertThat(published.teamId()).isEqualTo(200L);
        assertThat(published.teamName()).isEqualTo("Lions");
        assertThat(published.city()).isEqualTo("Montreal");
        assertThat(published.coachEmail()).isEqualTo("coach@test.com");
        assertThat(published.coachUserId()).isEqualTo(100L);
        assertThat(published.divisionInviteCode()).isEqualTo("LION-P-0001");

        // RFC B1 listeners all ran, in their respective phases
        verify(auditService).logAction(eq("TEAMS"), eq(200L), eq("PROVISION"),
                any(), any(), anyString());
        verify(emailService).sendTeamProvisioningEmail(
                eq("coach@test.com"), eq("Lions"), anyString(), any());
        verify(notificationService).send(
                eq(100L), eq("TEAM_PROVISIONED"), anyString(), anyString(), any());
    }

    @Test
    void facadeExistingUser_stillFansOutToListenersWithNullTempPassword() {
        User existing = User.builder().id(500L).email("existing@test.com").role(UserRole.PLAYER).build();
        when(teamRepository.existsByNameIgnoreCase("Eagles")).thenReturn(false);
        when(userRepository.existsByEmail("existing@test.com")).thenReturn(true);
        when(userRepository.findByEmail("existing@test.com"))
                .thenReturn(java.util.Optional.of(existing));
        when(userRepository.save(existing)).thenReturn(existing);
        when(teamRepository.save(any(Team.class))).thenAnswer(i -> {
            Team t = i.getArgument(0); t.setId(600L); return t;
        });
        when(teamStaffRepository.save(any(TeamStaff.class))).thenAnswer(i -> i.getArgument(0));
        when(divisionProvisioner.createDefault(eq(600L), eq("Elite")))
                .thenReturn(TeamDivision.builder().id(700L).name("Elite").playerInviteCode("EAGL-P-0001").build());

        facade.provision(new TeamProvisioningCommand(
                new TeamDetails("Eagles", null, null, "7v7"),
                new CoachDetails("existing@test.com", null, null),
                ProvisioningContext.adminDirect(null, null)));

        TeamProvisioned published = events.stream(TeamProvisioned.class).findFirst().orElseThrow();
        assertThat(published.isNewCoachUser()).isFalse();
        assertThat(published.coachTempPassword()).isNull();
        assertThat(existing.getRole()).isEqualTo(UserRole.COACH);

        // Email listener still fires on link-existing (welcome email path) — with null temp password
        verify(emailService).sendTeamProvisioningEmail(
                eq("existing@test.com"), eq("Eagles"), anyString(), eq(null));
    }

    // ────────────────────────────────────────────────────────────────────
    // Minimal test context: facade + core + B1 listeners + in-memory tx
    // ────────────────────────────────────────────────────────────────────
    @TestConfiguration
    @EnableTransactionManagement
    @Import({
            DefaultTeamProvisioningFacade.class,
            TeamProvisioningCore.class,
            TeamAuditListener.class,
            TeamEmailListener.class,
            TeamNotificationListener.class,
    })
    static class TestCtx {

        @Bean
        public PasswordEncoder passwordEncoder() {
            @SuppressWarnings("deprecation")
            PasswordEncoder noop = NoOpPasswordEncoder.getInstance();
            return noop;
        }

        @Bean
        public PlatformTransactionManager platformTransactionManager() {
            return new InMemoryTxManager();
        }
    }

    /** Minimal {@link PlatformTransactionManager} sufficient for phase semantics. */
    static class InMemoryTxManager
            extends org.springframework.transaction.support.AbstractPlatformTransactionManager
            implements ResourceTransactionManager {
        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object transaction,
                                         org.springframework.transaction.TransactionDefinition def) { /* noop */ }
        @Override protected void doCommit(
                org.springframework.transaction.support.DefaultTransactionStatus status) { /* noop */ }
        @Override protected void doRollback(
                org.springframework.transaction.support.DefaultTransactionStatus status) { /* noop */ }
        @Override public Object getResourceFactory() { return this; }
    }
}
