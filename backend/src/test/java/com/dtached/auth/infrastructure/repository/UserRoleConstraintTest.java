package com.dtached.auth.infrastructure.repository;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies the {@code users_role_check} CHECK constraint installed by
 * Flyway migration {@code V122__drop_team_manager_check.sql} (issue #861).
 *
 * <p>{@code @DataJpaTest} runs against H2 with {@code ddl-auto=create-drop},
 * so Flyway PostgreSQL-only migrations don't run here. We re-install the
 * production CHECK definition manually before each test to mirror the
 * post-V122 schema state, then verify:
 * <ul>
 *   <li>An insert with {@code role='COACH'} succeeds.</li>
 *   <li>An insert with {@code role='TEAM_MANAGER'} is rejected by the
 *       constraint, raising a runtime exception from the JPA layer.</li>
 * </ul>
 *
 * <p>Inserts go through a native query so the JPA enum mapping cannot
 * silently coerce a forbidden literal — we want to prove the DB layer
 * itself blocks the value.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:testdb-userrolechk;MODE=PostgreSQL"
})
class UserRoleConstraintTest {

    @Autowired private TestEntityManager em;

    @BeforeEach
    void installCheckConstraint() {
        EntityManager raw = em.getEntityManager();
        // Drop any prior incarnation, then install the V122 constraint.
        raw.createNativeQuery(
                "ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check"
        ).executeUpdate();
        raw.createNativeQuery(
                "ALTER TABLE users ADD CONSTRAINT users_role_check " +
                "CHECK (role IS NULL OR role IN ('ADMIN', 'STAFF', 'COACH', 'PLAYER'))"
        ).executeUpdate();
    }

    @Test
    void insertWithCoachRole_succeeds() {
        int rows = insertUser("coach-ok@test.com", "COACH");
        assertThat(rows).isEqualTo(1);
    }

    @Test
    void insertWithTeamManagerRole_isRejectedByCheckConstraint() {
        // H2 raises a check-constraint violation; the wrapping JPA layer surfaces
        // it as a PersistenceException with the constraint name embedded in the
        // chained cause message. We only need to prove the insert was rejected
        // (any column or row that matched would have returned 1).
        assertThatThrownBy(() -> insertUser("legacy-tm@test.com", "TEAM_MANAGER"))
                .isInstanceOf(RuntimeException.class);
    }

    private int insertUser(String email, String role) {
        return em.getEntityManager().createNativeQuery(
                "INSERT INTO users " +
                "(email, role, auth_provider, is_active, email_confirmed, " +
                " must_reset_password, notify_team_requests, notify_match_updates, " +
                " notify_event_eligibility, notify_roster_locks, two_factor_enabled, " +
                " failed_login_attempts, token_version, totp_failure_count, created_at) " +
                "VALUES (?1, ?2, 'LOCAL', TRUE, TRUE, FALSE, FALSE, FALSE, FALSE, FALSE, " +
                " FALSE, 0, 0, 0, CURRENT_TIMESTAMP)"
        )
                .setParameter(1, email)
                .setParameter(2, role)
                .executeUpdate();
    }
}
