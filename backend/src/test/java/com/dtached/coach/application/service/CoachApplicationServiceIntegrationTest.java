package com.dtached.coach.application.service;

import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.coach.infrastructure.repository.CoachApplicationRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.UnexpectedRollbackException;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import com.dtached.team.application.provisioning.impl.DefaultTeamProvisioningFacade;

/**
 * Proves {@link CoachApplicationService#approveAndProvision(Long)} tolerates
 * a facade failure under a real Spring transaction manager — the outer
 * transaction must commit {@code APPROVED} state even when the inner
 * provisioning transaction rolls back (tracks #370).
 *
 * <p>The existing unit tests in {@link CoachApplicationServiceTest} mock the
 * facade and never run through Spring's {@code TransactionInterceptor}, so
 * they miss the nested-transactional bug: when the outer {@code @Transactional}
 * (REQUIRED) sees the inner facade join (REQUIRED) and the inner throws,
 * Spring marks the shared tx as rollback-only and raises
 * {@link UnexpectedRollbackException} on commit — the admin gets a 500 instead
 * of the graceful fallback {@link Map}.
 *
 * <p>The fix is {@code @Transactional(propagation = REQUIRES_NEW)} on the
 * facade so the inner tx is independent. This test exercises the real
 * Spring transaction boundary (with the real
 * {@code DefaultTeamProvisioningFacade} and its {@code @Transactional}
 * proxy) by making {@link TeamRepository#existsByNameIgnoreCase(String)}
 * throw. The exception propagates through the facade's transactional
 * proxy so the {@code TransactionInterceptor} actually runs, which is the
 * only path that reproduces the rollback-only bug.
 *
 * <p>Uses the {@code smoke} profile so Flyway (PostgreSQL-only migrations)
 * stays disabled and Hibernate creates the H2 schema directly from entities.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("smoke")
class CoachApplicationServiceIntegrationTest {

    @Autowired private CoachApplicationService coachApplicationService;
    @Autowired private CoachApplicationRepository applicationRepo;
    @Autowired private UserRepository userRepo;

    // Spy so the repo keeps its Spring Data proxy (and @Transactional behaviour
    // on query methods) — stubbing only the one call the facade invokes.
    @MockitoSpyBean private TeamRepository teamRepository;

    @Test
    void approveAndProvision_returnsFallback_whenFacadeThrows_underRealTransactionManager() {
        // Unique email per run to stay decoupled from other smoke-profile tests.
        String email = "coach-approve-" + UUID.randomUUID() + "@test.com";
        User seededUser = userRepo.save(User.builder()
                .email(email)
                .passwordHash("x")
                .role(UserRole.PLAYER)
                .isActive(true)
                .build());

        CoachApplication seededApp = applicationRepo.save(CoachApplication.builder()
                .user(seededUser)
                .fullName("Alice Smith")
                .email(email)
                .teamName("Lions-" + UUID.randomUUID())
                .city("Montreal")
                .status("APPLIED")
                .build());

        // Force the inner facade's @Transactional body to throw. This is
        // how the real bug surfaces in production (Stripe outage, DB blip,
        // duplicate team name, …) — anything unchecked inside the facade.
        doThrow(new IllegalArgumentException("simulated provisioning failure"))
                .when(teamRepository).existsByNameIgnoreCase(anyString());

        AtomicReference<Map<String, Object>> captured = new AtomicReference<>();

        // With the old REQUIRED propagation on the facade, the shared
        // outer tx gets marked rollback-only, and the catch in
        // approveAndProvision cannot save it — commit raises
        // UnexpectedRollbackException. With REQUIRES_NEW, the inner tx
        // rolls back on its own and the outer continues cleanly.
        assertThatCode(() -> captured.set(
                        coachApplicationService.approveAndProvision(seededApp.getId())))
                .as("approveAndProvision must not leak UnexpectedRollbackException "
                        + "when the inner facade tx fails (issue #370)")
                .doesNotThrowAnyException();

        Map<String, Object> fallback = captured.get();
        assertThat(fallback).containsEntry("applicationId", seededApp.getId());
        assertThat((String) fallback.get("message"))
                .startsWith("Approved but team provisioning failed");

        // Outer tx committed: application is APPROVED.
        CoachApplication afterCommit = applicationRepo.findById(seededApp.getId()).orElseThrow();
        assertThat(afterCommit.getStatus())
                .as("outer tx must commit APPROVED state despite inner failure")
                .isEqualTo("APPROVED");

        // Coach was promoted (side-effect of the outer-tx approve() path).
        User afterCommitUser = userRepo.findById(seededUser.getId()).orElseThrow();
        assertThat(afterCommitUser.getRole()).isEqualTo(UserRole.COACH);
    }
}
