package com.dtached.admin.application.service;

import com.dtached.team.domain.event.TeamProvisioned;
import com.dtached.notification.application.listener.TeamEmailListener;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamOnboardingRequest;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.dtached.team.application.service.TeamOnboardingService;
import com.dtached.team.application.service.TeamService;

/**
 * Verifies {@link AdminOnboardingService#approveAndMark(Long, User)} is atomic:
 * when {@code markRequestApproved} fails, the whole unit rolls back — and in
 * particular the {@code AFTER_COMMIT} welcome-email listener does NOT fire.
 *
 * <p>This is the regression net for issue #371. Previously the controller ran
 * the provisioning facade and {@code markRequestApproved} in two separate
 * transactions: a failure of the second call left the team provisioned and
 * the welcome email dispatched, while the onboarding-request row was still
 * flagged {@code APPLIED}. Wrapping both in a single {@code @Transactional}
 * service method makes the welcome-email listener — bound to
 * {@code AFTER_COMMIT} of the outer transaction — only fire when both steps
 * succeed.
 *
 * <p>Real Spring context (no JPA / web) with an in-memory transaction
 * manager, sufficient to honour transactional semantics and listener phase
 * contracts.
 */
@ExtendWith(SpringExtension.class)
@SpringJUnitConfig(classes = AdminOnboardingServiceIntegrationTest.TestCtx.class)
@ActiveProfiles("test")
@RecordApplicationEvents
class AdminOnboardingServiceIntegrationTest {

    @Autowired private AdminOnboardingService adminOnboardingService;
    @Autowired private ApplicationEventPublisher events;
    @Autowired private ApplicationEvents recordedEvents;

    @MockitoBean private TeamProvisioningFacade teamProvisioningFacade;
    @MockitoBean private TeamOnboardingService teamOnboardingService;
    @MockitoBean private TeamService teamService;
    @MockitoBean private TeamEmailListener teamEmailListener;

    @Test
    void approveAndMark_whenMarkApprovedFails_rollsBackAndDoesNotFireWelcomeEmail() {
        // Arrange: request exists, facade publishes TeamProvisioned (as the real
        // facade does inside its transaction) then returns, but markRequestApproved fails.
        Long requestId = 42L;
        TeamOnboardingRequest request = TeamOnboardingRequest.builder()
                .id(requestId)
                .teamName("Lions")
                .coachEmail("coach@test.com")
                .coachFirstName("Alice")
                .coachLastName("Smith")
                .city("Montreal")
                .status("APPLIED")
                .build();
        when(teamOnboardingService.findRequestById(requestId)).thenReturn(request);

        ProvisionedTeam provisioned = new ProvisionedTeam(
                200L, "Lions", "DTX-LIONS1",
                100L, 300L, "LION-P-0001",
                "coach@test.com", "TempPass123!", true);
        when(teamProvisioningFacade.provision(any(TeamProvisioningCommand.class)))
                .thenAnswer(i -> {
                    // Emulate the real facade publishing a TeamProvisioned event inside
                    // the outer transaction. AFTER_COMMIT listeners (incl. welcome email)
                    // will only fire if the outer transaction actually commits.
                    events.publishEvent(TeamProvisioned.of(
                            provisioned.teamId(),
                            provisioned.teamName(),
                            provisioned.teamTag(),
                            "Montreal",
                            provisioned.coachUserId(),
                            provisioned.coachEmail(),
                            provisioned.coachTempPassword(),
                            provisioned.divisionInviteCode()));
                    return provisioned;
                });
        when(teamService.findById(200L)).thenReturn(new Team());

        doThrow(new RuntimeException("DB hiccup"))
                .when(teamOnboardingService).markRequestApproved(eq(requestId), any(Team.class));

        // Act & Assert: service throws → outer tx rolls back
        assertThatThrownBy(() -> adminOnboardingService.approveAndMark(requestId, null))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("DB hiccup");

        // Welcome-email listener MUST NOT have fired — AFTER_COMMIT never reached
        // because the outer transaction rolled back.
        verify(teamEmailListener, never()).on(any(TeamProvisioned.class));
    }

    @Test
    void approveAndMark_happyPath_returnsProvisionedTeamAndMarksRequest() {
        Long requestId = 7L;
        TeamOnboardingRequest request = TeamOnboardingRequest.builder()
                .id(requestId)
                .teamName("Eagles")
                .coachEmail("eagles@test.com")
                .coachFirstName("Bob")
                .coachLastName("Jones")
                .status("APPLIED")
                .build();
        when(teamOnboardingService.findRequestById(requestId)).thenReturn(request);

        Team team = new Team();
        ProvisionedTeam provisioned = new ProvisionedTeam(
                600L, "Eagles", "DTX-EAGLE1",
                500L, 700L, "EAGL-P-0001",
                "eagles@test.com", null, false);
        when(teamProvisioningFacade.provision(any(TeamProvisioningCommand.class))).thenReturn(provisioned);
        when(teamService.findById(600L)).thenReturn(team);

        ProvisionedTeam result = adminOnboardingService.approveAndMark(requestId, null);

        assertThat(result).isSameAs(provisioned);
        verify(teamProvisioningFacade).provision(any(TeamProvisioningCommand.class));
        verify(teamOnboardingService).markRequestApproved(requestId, team);
    }

    @Test
    void approveAndMark_whenRequestNotPending_throwsAndDoesNotProvision() {
        Long requestId = 99L;
        TeamOnboardingRequest request = TeamOnboardingRequest.builder()
                .id(requestId)
                .teamName("Stale")
                .status("APPROVED")
                .coachEmail("stale@test.com")
                .build();
        when(teamOnboardingService.findRequestById(requestId)).thenReturn(request);

        assertThatThrownBy(() -> adminOnboardingService.approveAndMark(requestId, null))
                .isInstanceOf(IllegalStateException.class);

        verify(teamProvisioningFacade, never()).provision(any(TeamProvisioningCommand.class));
        verify(teamOnboardingService, never()).markRequestApproved(any(), any());
        assertThat(recordedEvents.stream(TeamProvisioned.class)).isEmpty();
    }

    // ────────────────────────────────────────────────────────────────────
    // Test context: real AdminOnboardingService + in-memory tx manager
    // ────────────────────────────────────────────────────────────────────
    @TestConfiguration
    @EnableTransactionManagement
    @Import(AdminOnboardingService.class)
    static class TestCtx {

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
