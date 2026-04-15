package com.dtached.auth.spring.events;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.spring.token.PasswordAuthenticationToken;
import com.dtached.model.User;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves {@link LockoutEventListener} honours its
 * {@code @Transactional(propagation = REQUIRES_NEW)} contract — the
 * failed-attempt counter must persist even when the outer login transaction
 * rolls back (tracks #375).
 *
 * <p>The 11 unit tests in {@link LockoutEventListenerTest} all mock
 * {@link UserRepository}, so Spring's transaction interceptor never runs.
 * A regression that dropped {@code REQUIRES_NEW} would go unnoticed there
 * but would silently lose lockout state in production on every bad-password
 * attempt. This test drives a real parent transaction that rolls back after
 * publishing the failure event and asserts the counter persisted anyway.
 *
 * <p>Uses the {@code smoke} profile so Flyway (PostgreSQL-only migrations)
 * stays disabled and Hibernate creates the H2 schema directly from entities.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("smoke")
class LockoutEventListenerRollbackIntegrationTest {

    @Autowired private UserRepository userRepository;
    @Autowired private ApplicationEventPublisher publisher;
    @Autowired private PlatformTransactionManager txManager;

    @Test
    void failureCounter_persistsThroughOuterRollback() {
        User seeded = userRepository.save(User.builder()
                .email("lockout-rollback@test.com")
                .passwordHash("x")
                .role(UserRole.PLAYER)
                .isActive(true)
                .failedLoginAttempts(0)
                .build());

        TransactionTemplate tx = new TransactionTemplate(txManager);

        try {
            tx.executeWithoutResult(status -> {
                publisher.publishEvent(new AuthenticationFailureBadCredentialsEvent(
                        PasswordAuthenticationToken.unauthenticated(
                                "lockout-rollback@test.com", "wrong-pw", AuthContext.empty()),
                        new BadCredentialsException("simulated")));
                status.setRollbackOnly();
            });
        } catch (Exception ignored) {
            // The rollback is the point; TransactionTemplate may or may not throw
            // depending on how Spring bubbles the rollback marker — either way,
            // the REQUIRES_NEW commit has already happened by the time we get here.
        }

        User after = userRepository.findById(seeded.getId()).orElseThrow();
        assertThat(after.getFailedLoginAttempts())
                .as("REQUIRES_NEW must commit counter independently of outer rollback")
                .isGreaterThan(0);
    }
}
