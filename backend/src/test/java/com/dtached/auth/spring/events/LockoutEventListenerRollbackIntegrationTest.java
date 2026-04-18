package com.dtached.auth.application.listener;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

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
        // Unique email per test run so this test doesn't couple to other smoke-profile
        // tests that might land later and query the users table.
        String email = "lockout-rollback-" + UUID.randomUUID() + "@test.com";
        User seeded = userRepository.save(User.builder()
                .email(email)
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
                                email, "wrong-pw", AuthContext.empty()),
                        new BadCredentialsException("simulated")));
                status.setRollbackOnly();
            });
        } catch (UnexpectedRollbackException ignored) {
            // setRollbackOnly() causes Spring to raise UnexpectedRollbackException on
            // commit; the REQUIRES_NEW inner transaction has already committed by then,
            // so swallowing is safe. Narrow so real test-setup failures (NPE etc.)
            // surface as their actual cause rather than a misleading counter check.
        }

        User after = userRepository.findById(seeded.getId()).orElseThrow();
        assertThat(after.getFailedLoginAttempts())
                .as("REQUIRES_NEW must commit counter independently of outer rollback")
                .isGreaterThan(0);
        assertThat(after.getLockedUntil())
                .as("single failure must not engage lockout (MAX_FAILED_ATTEMPTS = 5)")
                .isNull();
    }
}
