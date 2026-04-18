package com.dtached.team.application.provisioning.impl;

import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.application.provisioning.CoachDetails;
import com.dtached.team.application.provisioning.ProvisionedTeam;
import com.dtached.team.application.provisioning.ProvisioningContext;
import com.dtached.team.application.provisioning.TeamDetails;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;
import com.dtached.team.application.provisioning.TeamProvisioningFacade;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

/**
 * Proves acceptance criterion #2 of issue #370: when the facade's inner
 * transaction fails, the <i>caller's</i> outer transaction is NOT marked
 * rollback-only and CAN commit independently.
 *
 * <p>The sibling {@link TeamProvisioningFacadeFanoutIntegrationTest} covers
 * listener fan-out under a known-active (in-memory, no-op) transaction
 * manager — it is deliberately incapable of distinguishing {@code REQUIRED}
 * from {@code REQUIRES_NEW} propagation, which is exactly the boundary this
 * test exercises.
 *
 * <p><b>Setup</b> — boot the real Spring context under the {@code smoke}
 * profile (H2 + {@code create-drop}, Flyway disabled; matches
 * {@link com.dtached.coach.application.service.CoachApplicationServiceIntegrationTest}). An
 * outer {@link TransactionTemplate} wraps a call to
 * {@link TeamProvisioningFacade#provision}; the facade is forced to throw by
 * stubbing {@link TeamRepository#existsByNameIgnoreCase(String)} — same
 * trick as the coach-application integration test, so the exception crosses
 * a real {@code TransactionInterceptor} proxy.
 *
 * <p><b>Assertions</b> — after the outer template completes:
 * <ul>
 *   <li>The outer-tx write (a {@link User} persisted <i>before</i> the
 *       facade call) survives — proving the outer tx committed.</li>
 *   <li>No {@link UnexpectedRollbackException} leaks from the outer commit,
 *       which is what {@code REQUIRED} propagation WOULD have raised.</li>
 * </ul>
 * This is the missing production-transaction-manager proof of REQUIRES_NEW
 * isolation that the existing in-memory fanout test could not provide.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("smoke")
class TeamProvisioningFacadePropagationIntegrationTest {

    @Autowired private TeamProvisioningFacade facade;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private UserRepository userRepository;

    // Spy so other repo methods keep their Spring Data proxy; we only force
    // the one method the facade's core calls first.
    @MockitoSpyBean private TeamRepository teamRepository;

    @Test
    void outerTransactionCommits_whenFacadeInnerTransactionRollsBack() {
        // Force the facade's inner @Transactional body to throw. Under
        // REQUIRED propagation this would mark the outer tx rollback-only;
        // under REQUIRES_NEW (the fix) the inner tx rolls back on its own.
        doThrow(new IllegalArgumentException("simulated provisioning failure"))
                .when(teamRepository).existsByNameIgnoreCase(anyString());

        String outerEmail = "outer-committed-" + UUID.randomUUID() + "@test.com";
        String innerTeamName = "Lions-" + UUID.randomUUID();
        AtomicReference<Long> outerUserId = new AtomicReference<>();
        AtomicReference<Throwable> innerFailure = new AtomicReference<>();

        TransactionTemplate outerTx = new TransactionTemplate(transactionManager);

        // Outer-tx writes the User first, then calls the facade. The catch
        // swallows the inner failure the way a real caller (e.g.
        // approveAndProvision) would, so the outer tx reaches commit.
        // NB: we catch {@link RuntimeException} — Spring's
        // {@code PersistenceExceptionTranslationInterceptor} wraps the
        // underlying {@link IllegalArgumentException} into a
        // {@link org.springframework.dao.InvalidDataAccessApiUsageException}
        // when it crosses a repository-proxy boundary, so the raw type is
        // not what the caller sees.
        assertThatCode(() -> outerTx.executeWithoutResult(status -> {
            User outerWrite = userRepository.save(User.builder()
                    .email(outerEmail)
                    .passwordHash("x")
                    .role(UserRole.PLAYER)
                    .isActive(true)
                    .build());
            outerUserId.set(outerWrite.getId());

            try {
                ProvisionedTeam ignored = facade.provision(new TeamProvisioningCommand(
                        new TeamDetails(innerTeamName, "Montreal", null, "7v7"),
                        new CoachDetails("coach-" + UUID.randomUUID() + "@test.com", "Alice", "Smith"),
                        ProvisioningContext.adminDirect(null, null)));
                // Should not reach here — the stub throws before any save.
                throw new AssertionError("facade.provision was expected to throw, got " + ignored);
            } catch (RuntimeException expected) {
                innerFailure.set(expected);
            }
        }))
                .as("outer commit must not raise UnexpectedRollbackException "
                        + "when the inner facade tx rolls back (issue #370 AC #2)")
                .doesNotThrowAnyException();

        // Inner facade really did throw (so the transaction boundary was crossed).
        // Either the raw IllegalArgumentException or Spring's DAO translation
        // of it — both prove the facade's @Transactional proxy rolled back.
        assertThat(innerFailure.get())
                .as("inner facade must have thrown — otherwise the test is a no-op")
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("simulated provisioning failure");

        // Outer tx committed: its pre-facade write is visible after commit.
        // With REQUIRED propagation the outer would have been marked
        // rollback-only and this row would be absent.
        assertThat(userRepository.findById(outerUserId.get()))
                .as("outer-tx User write must survive the inner facade rollback")
                .isPresent()
                .get()
                .extracting(User::getEmail)
                .isEqualTo(outerEmail);
    }
}
