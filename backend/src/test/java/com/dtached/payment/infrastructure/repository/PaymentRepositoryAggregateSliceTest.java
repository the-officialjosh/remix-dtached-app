package com.dtached.payment.infrastructure.repository;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} slice test for the K.5 aggregate queries added to
 * {@link PaymentRepository} (issue #834).
 *
 * <p>Flyway is disabled and the schema is rebuilt from entities via
 * {@code create-drop} so PostgreSQL-only Flyway migrations are skipped and
 * H2 can execute the aggregate queries against its in-memory schema.
 *
 * <p>Only the {@code paymentStatusAggregate} and {@code paymentsByEventAggregate}
 * methods are exercised here. Basic repository behaviour (soft-delete, FK
 * integrity) is covered by the companion {@link PaymentRepositoryTest}.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PaymentRepositoryAggregateSliceTest {

    @Autowired private TestEntityManager em;
    @Autowired private PaymentRepository repository;

    private User persistUser(String email) {
        return em.persist(User.builder()
                .email(email)
                .authProvider(AuthProvider.LOCAL)
                .build());
    }

    // ─── paymentStatusAggregate ───

    /**
     * Seed 3 payments (COMPLETED, COMPLETED, PENDING); assert the aggregate
     * returns a row per status with the correct counts and revenue sums.
     */
    @Test
    void paymentStatusAggregate_groupsByStatusWithCountsAndSums() {
        User user = persistUser("agg-slice@example.com");

        em.persist(Payment.builder()
                .user(user).amountCents(10000).paymentType("TEAM_REG").status("COMPLETED").build());
        em.persist(Payment.builder()
                .user(user).amountCents(20000).paymentType("TEAM_REG").status("COMPLETED").build());
        em.persist(Payment.builder()
                .user(user).amountCents(5000).paymentType("TEAM_REG").status("PENDING").build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.paymentStatusAggregate();

        // Map status → row for order-independent assertions
        Map<String, Object[]> byStatus = rows.stream()
                .collect(Collectors.toMap(r -> (String) r[0], r -> r));

        assertThat(byStatus).containsKeys("COMPLETED", "PENDING");

        Object[] completed = byStatus.get("COMPLETED");
        assertThat(((Number) completed[1]).longValue()).as("COMPLETED count").isEqualTo(2L);
        assertThat(((Number) completed[2]).longValue()).as("COMPLETED sum cents").isEqualTo(30000L);

        Object[] pending = byStatus.get("PENDING");
        assertThat(((Number) pending[1]).longValue()).as("PENDING count").isEqualTo(1L);
        assertThat(((Number) pending[2]).longValue()).as("PENDING sum cents").isEqualTo(5000L);
    }

    /** Soft-deleted payments must be excluded from the aggregate. */
    @Test
    void paymentStatusAggregate_excludesSoftDeletedRows() {
        User user = persistUser("agg-soft-delete@example.com");

        em.persist(Payment.builder()
                .user(user).amountCents(9900).paymentType("TEAM_REG").status("COMPLETED").build());
        // Soft-deleted row — must NOT appear in the aggregate
        em.persist(Payment.builder()
                .user(user).amountCents(9900).paymentType("TEAM_REG").status("COMPLETED")
                .deletedAt(java.time.LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.paymentStatusAggregate();

        Map<String, Object[]> byStatus = rows.stream()
                .collect(Collectors.toMap(r -> (String) r[0], r -> r));

        assertThat(byStatus).containsKey("COMPLETED");
        assertThat(((Number) byStatus.get("COMPLETED")[1]).longValue())
                .as("soft-deleted payment must be excluded from count")
                .isEqualTo(1L);
    }

    /** Empty table returns an empty result list — no NPE. */
    @Test
    void paymentStatusAggregate_returnsEmptyListWhenNoPayments() {
        List<Object[]> rows = repository.paymentStatusAggregate();
        assertThat(rows).isEmpty();
    }

    // ─── paymentsByEventAggregate ───

    /**
     * Payments with no {@code event_registration_id} should appear in the
     * null-event bucket of the per-event aggregate.
     */
    @Test
    void paymentsByEventAggregate_groupsUnlinkedPaymentsIntoNullBucket() {
        User user = persistUser("event-agg@example.com");

        em.persist(Payment.builder()
                .user(user).amountCents(5000).paymentType("PLAYER_PASS").status("COMPLETED").build());
        em.persist(Payment.builder()
                .user(user).amountCents(5000).paymentType("PLAYER_PASS").status("PENDING").build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.paymentsByEventAggregate();

        assertThat(rows).hasSize(1);
        Object[] row = rows.get(0);
        assertThat(row[0]).as("eventId must be null for unlinked payments").isNull();
        assertThat(row[1]).as("eventName must be null for unlinked payments").isNull();
        assertThat(((Number) row[2]).longValue()).as("totalCount").isEqualTo(2L);
        assertThat(((Number) row[3]).longValue()).as("paidCount").isEqualTo(1L);
        assertThat(((Number) row[4]).longValue()).as("paidRevenueCents").isEqualTo(5000L);
    }

    /**
     * Payments linked via an {@code EventRegistration} must group into an
     * event bucket; unlinked payments land in the null bucket; the event bucket
     * must appear BEFORE the null bucket (ORDER BY validates the CASE expression).
     *
     * <p>Graph seeded: 1 TournamentEvent → 1 EventRegistration → 2 payments
     * (COMPLETED $120, PENDING $60). Plus 1 unlinked PENDING $30.
     */
    @Test
    void paymentsByEventAggregate_linkedPaymentsGroupByEvent_andEventBucketPrecedesNullBucket() {
        User user = persistUser("event-join-agg@example.com");

        // --- event graph ---
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Summer Bowl")
                .startDate(LocalDate.now().plusDays(14))
                .endDate(LocalDate.now().plusDays(15))
                .build());
        Team team = em.persist(Team.builder()
                .name("Storm")
                .build());
        EventRegistration reg = em.persist(EventRegistration.builder()
                .event(event)
                .team(team)
                .build());
        em.flush(); // flush so reg.id is populated

        // Two payments linked to the event registration
        em.persist(Payment.builder()
                .user(user).amountCents(12000).paymentType("TEAM_REG").status("COMPLETED")
                .eventRegistrationId(reg.getId()).build());
        em.persist(Payment.builder()
                .user(user).amountCents(6000).paymentType("TEAM_REG").status("PENDING")
                .eventRegistrationId(reg.getId()).build());

        // One unlinked (null-event) payment
        em.persist(Payment.builder()
                .user(user).amountCents(3000).paymentType("PLAYER_PASS").status("PENDING").build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.paymentsByEventAggregate();

        assertThat(rows).as("must return exactly 2 buckets: event + null").hasSize(2);

        // First row: the event bucket (ORDER BY puts non-null event first)
        Object[] eventBucket = rows.get(0);
        assertThat(((Number) eventBucket[0]).longValue())
                .as("eventId must match the seeded event").isEqualTo(event.getId());
        assertThat(eventBucket[1]).as("eventName must match").isEqualTo("Summer Bowl");
        assertThat(((Number) eventBucket[2]).longValue()).as("totalCount for event bucket").isEqualTo(2L);
        assertThat(((Number) eventBucket[3]).longValue()).as("paidCount for event bucket").isEqualTo(1L);
        assertThat(((Number) eventBucket[4]).longValue())
                .as("paidRevenueCents for event bucket — only the COMPLETED payment").isEqualTo(12000L);

        // Second row: the null bucket
        Object[] nullBucket = rows.get(1);
        assertThat(nullBucket[0]).as("eventId must be null for unlinked payments").isNull();
        assertThat(nullBucket[1]).as("eventName must be null for unlinked payments").isNull();
        assertThat(((Number) nullBucket[2]).longValue()).as("totalCount for null bucket").isEqualTo(1L);
        assertThat(((Number) nullBucket[3]).longValue()).as("paidCount for null bucket").isEqualTo(0L);
        assertThat(((Number) nullBucket[4]).longValue()).as("paidRevenueCents for null bucket").isEqualTo(0L);
    }
}
