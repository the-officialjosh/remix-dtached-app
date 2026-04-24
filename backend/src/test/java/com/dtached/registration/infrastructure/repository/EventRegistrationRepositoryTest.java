package com.dtached.registration.infrastructure.repository;

import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.team.domain.entity.Team;
import com.dtached.event.domain.entity.TournamentEvent;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Canonical {@link DataJpaTest} example (tracks issue #338).
 *
 * <p>Validates that {@link EventRegistrationRepository#findByIdWithEventTeamPackage}
 * returns a fully-hydrated entity graph — {@code event}, {@code team}, and
 * {@code selectedPackage} are eagerly fetched via {@code JOIN FETCH} so callers
 * can read them without triggering lazy loads. A regression where someone
 * drops a {@code JOIN FETCH} clause will fail at this test instead of silently
 * degrading the checkout hot path to N+1 queries.
 *
 * <p>Assertions use {@link Hibernate#isInitialized} because {@code @DataJpaTest}
 * wraps each method in an open transaction; simply reading a lazy association
 * would transparently resolve it via an extra SELECT, masking the bug.
 *
 * <p>Flyway is disabled via {@code @TestPropertySource} so Hibernate can build
 * the schema from entities against H2 — the production Flyway migrations use
 * PostgreSQL-only syntax that H2 rejects.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        // Issue #379 — enable Hibernate query counters so the bulk-load test
        // can assert "exactly one SELECT" instead of relying on timing.
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class EventRegistrationRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventRegistrationRepository repository;
    @Autowired private EntityManagerFactory emf;

    @Test
    void findByIdWithEventTeamPackage_hydratesAllAssociations() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        EventPackage pkg = em.persist(EventPackage.builder()
                .event(event)
                .name("Standard")
                .price(new BigDecimal("100.00"))
                .build());
        EventRegistration reg = em.persist(EventRegistration.builder()
                .event(event)
                .team(team)
                .selectedPackage(pkg)
                .build());

        em.flush();
        em.clear();

        EventRegistration found = repository.findByIdWithEventTeamPackage(reg.getId())
                .orElseThrow();

        assertThat(Hibernate.isInitialized(found.getEvent()))
                .as("event must be eager-fetched by JOIN FETCH").isTrue();
        assertThat(Hibernate.isInitialized(found.getTeam()))
                .as("team must be eager-fetched by JOIN FETCH").isTrue();
        assertThat(Hibernate.isInitialized(found.getSelectedPackage()))
                .as("selectedPackage must be eager-fetched by LEFT JOIN FETCH").isTrue();

        assertThat(found.getEvent().getName()).isEqualTo("Spring Cup");
        assertThat(found.getTeam().getName()).isEqualTo("Bandits");
        assertThat(found.getSelectedPackage().getName()).isEqualTo("Standard");
    }

    @Test
    void findByIdWithEventTeamPackage_returnsEmptyForUnknownId() {
        assertThat(repository.findByIdWithEventTeamPackage(Long.MAX_VALUE)).isEmpty();
    }

    // ========== findByEventIdAndTeamId (#341) ==========

    /**
     * Verifies the single-query path used by
     * {@code RegistrationService.findTeamRegistration}: one indexed lookup by
     * (event_id, team_id) instead of loading every team registration and filtering
     * in memory (the O(N) scan replaced by issue #341).
     */
    @Test
    void findByEventIdAndTeamId_returnsRegistrationForMatchingEventAndTeam() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        EventRegistration reg = em.persist(EventRegistration.builder()
                .event(event)
                .team(team)
                .build());

        em.flush();
        em.clear();

        java.util.Optional<EventRegistration> found =
                repository.findByEventIdAndTeamId(event.getId(), team.getId());

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(reg.getId());
    }

    @Test
    void findByEventIdAndTeamId_returnsEmptyWhenTeamNotRegistered() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        // Deliberately do NOT register the team.
        em.flush();
        em.clear();

        java.util.Optional<EventRegistration> found =
                repository.findByEventIdAndTeamId(event.getId(), team.getId());

        assertThat(found).isEmpty();
    }

    @Test
    void findByEventIdAndTeamId_doesNotReturnRegistrationForDifferentEvent() {
        TournamentEvent event1 = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        TournamentEvent event2 = em.persist(TournamentEvent.builder()
                .name("Fall Classic")
                .startDate(LocalDate.now().plusDays(30))
                .endDate(LocalDate.now().plusDays(31))
                .build());
        Team team = em.persist(Team.builder()
                .name("Bandits")
                .build());
        // Register team only for event1.
        em.persist(EventRegistration.builder()
                .event(event1)
                .team(team)
                .build());

        em.flush();
        em.clear();

        // Querying event2 must return empty even though the team exists.
        java.util.Optional<EventRegistration> found =
                repository.findByEventIdAndTeamId(event2.getId(), team.getId());

        assertThat(found).isEmpty();
    }

    // ========== findAllByIdWithEventTeamPackage (#379) ==========

    /**
     * Issue #379 — the batched variant must hydrate N registrations in a
     * single SELECT. If someone replaces the {@code IN :ids} clause with a
     * per-id loop this test fails loudly.
     */
    @Test
    void findAllByIdWithEventTeamPackage_issuesSingleQueryForManyIds() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        EventPackage pkg = em.persist(EventPackage.builder()
                .event(event)
                .name("Standard")
                .price(new BigDecimal("100.00"))
                .build());

        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Team team = em.persist(Team.builder().name("Team " + i).build());
            EventRegistration reg = em.persist(EventRegistration.builder()
                    .event(event)
                    .team(team)
                    .selectedPackage(pkg)
                    .build());
            ids.add(reg.getId());
        }
        em.flush();
        em.clear();

        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        stats.clear();

        List<EventRegistration> found = repository.findAllByIdWithEventTeamPackage(ids);

        assertThat(found).hasSize(10);
        assertThat(stats.getQueryExecutionCount())
                .as("batched load must issue exactly one SQL query for N ids")
                .isEqualTo(1);

        for (EventRegistration reg : found) {
            assertThat(Hibernate.isInitialized(reg.getEvent()))
                    .as("event must be eager-fetched by JOIN FETCH").isTrue();
            assertThat(Hibernate.isInitialized(reg.getTeam()))
                    .as("team must be eager-fetched by JOIN FETCH").isTrue();
            assertThat(Hibernate.isInitialized(reg.getSelectedPackage()))
                    .as("selectedPackage must be eager-fetched by LEFT JOIN FETCH").isTrue();
        }
    }

    // ========== findIdsBySelectedPackageId + deleteByIdIn (package force-delete) ==========

    /**
     * Backs {@code EventService.deletePackage} cascade path — admins force-deleting
     * a package need to find every team registration that picked it, then bulk-delete
     * by id. This test covers both the id projection and the bulk delete.
     */
    @Test
    void findIdsBySelectedPackageId_returnsOnlyMatchingRegistrations() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        EventPackage target = em.persist(EventPackage.builder()
                .event(event).name("Premium").price(new BigDecimal("200.00")).build());
        EventPackage other = em.persist(EventPackage.builder()
                .event(event).name("Basic").price(new BigDecimal("100.00")).build());

        Team t1 = em.persist(Team.builder().name("Alpha").build());
        Team t2 = em.persist(Team.builder().name("Bravo").build());
        Team t3 = em.persist(Team.builder().name("Charlie").build());
        EventRegistration r1 = em.persist(EventRegistration.builder()
                .event(event).team(t1).selectedPackage(target).build());
        EventRegistration r2 = em.persist(EventRegistration.builder()
                .event(event).team(t2).selectedPackage(target).build());
        em.persist(EventRegistration.builder()
                .event(event).team(t3).selectedPackage(other).build());

        em.flush();
        em.clear();

        List<Long> ids = repository.findIdsBySelectedPackageId(target.getId());
        assertThat(ids).containsExactlyInAnyOrder(r1.getId(), r2.getId());

        int deleted = repository.deleteByIdIn(ids);
        em.flush();
        em.clear();

        assertThat(deleted).isEqualTo(2);
        assertThat(repository.findAll()).hasSize(1); // only the "other" package reg survives
    }

    // ========== countByEventAndDivision (#815 K.2) ==========

    /**
     * Validates the grouped projection that feeds the admin ops overview's
     * registration-counts widget (K.2, issue #815). The aggregate rolls up
     * on (event, division) so the service can fold by event id.
     */
    @Test
    void countByEventAndDivision_groupsRowsByEventAndDivision() {
        TournamentEvent eventA = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        TournamentEvent eventB = em.persist(TournamentEvent.builder()
                .name("Fall Classic")
                .startDate(LocalDate.now().plusDays(30))
                .endDate(LocalDate.now().plusDays(31))
                .build());
        com.dtached.event.domain.entity.EventDivision elite =
                em.persist(com.dtached.event.domain.entity.EventDivision.builder()
                        .event(eventA).name("Elite").build());
        com.dtached.event.domain.entity.EventDivision u16 =
                em.persist(com.dtached.event.domain.entity.EventDivision.builder()
                        .event(eventA).name("16U").build());

        Team t1 = em.persist(Team.builder().name("Alpha").build());
        Team t2 = em.persist(Team.builder().name("Bravo").build());
        Team t3 = em.persist(Team.builder().name("Charlie").build());
        Team t4 = em.persist(Team.builder().name("Delta").build());

        // eventA / elite  -> 2
        em.persist(EventRegistration.builder().event(eventA).team(t1).division(elite).build());
        em.persist(EventRegistration.builder().event(eventA).team(t2).division(elite).build());
        // eventA / 16U    -> 1
        em.persist(EventRegistration.builder().event(eventA).team(t3).division(u16).build());
        // eventB / null   -> 1 (un-assigned division)
        em.persist(EventRegistration.builder().event(eventB).team(t4).build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.countByEventAndDivision();

        // 3 event/division groups: (A,elite), (A,16U), (B,null)
        assertThat(rows).hasSize(3);

        // assertion tolerant to ordering — match on (eventId, divisionId, count)
        long sum = rows.stream().mapToLong(r -> ((Number) r[4]).longValue()).sum();
        assertThat(sum).isEqualTo(4);

        // eventA / elite bucket
        Object[] eliteRow = rows.stream()
                .filter(r -> eventA.getId().equals(r[0]) && elite.getId().equals(r[2]))
                .findFirst().orElseThrow();
        assertThat(eliteRow[1]).isEqualTo("Spring Cup");
        assertThat(eliteRow[3]).isEqualTo("Elite");
        assertThat(((Number) eliteRow[4]).longValue()).isEqualTo(2L);

        // eventB bucket with null division
        Object[] nullDivRow = rows.stream()
                .filter(r -> eventB.getId().equals(r[0]) && r[2] == null)
                .findFirst().orElseThrow();
        assertThat(((Number) nullDivRow[4]).longValue()).isEqualTo(1L);
    }

    // ========== rosterCompletionAggregate (#828 K.4) ==========

    /**
     * Validates the single-row roster-completion aggregate that feeds
     * the admin ops overview (K.4, issue #828). Columns:
     * totalRegistrations, totalSlotsPurchased, teamsRosterComplete.
     */
    @Test
    void rosterCompletionAggregate_sumsPurchasedSlotsAndLockedCount() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team t1 = em.persist(Team.builder().name("Alpha").build());
        Team t2 = em.persist(Team.builder().name("Bravo").build());
        Team t3 = em.persist(Team.builder().name("Charlie").build());

        em.persist(EventRegistration.builder()
                .event(event).team(t1).purchasedSlots(12).rosterLocked(true).build());
        em.persist(EventRegistration.builder()
                .event(event).team(t2).purchasedSlots(10).rosterLocked(false).build());
        em.persist(EventRegistration.builder()
                .event(event).team(t3).purchasedSlots(8).rosterLocked(true).build());

        em.flush();
        em.clear();

        List<Object[]> rows = repository.rosterCompletionAggregate();

        assertThat(rows).hasSize(1);
        Object[] row = rows.get(0);
        assertThat(((Number) row[0]).longValue()).as("totalRegistrations").isEqualTo(3L);
        assertThat(((Number) row[1]).longValue()).as("totalSlotsPurchased").isEqualTo(30L);
        assertThat(((Number) row[2]).longValue()).as("teamsRosterComplete").isEqualTo(2L);
    }

    @Test
    void rosterCompletionAggregate_returnsZerosOnEmptyTable() {
        List<Object[]> rows = repository.rosterCompletionAggregate();
        assertThat(rows).hasSize(1);
        Object[] row = rows.get(0);
        assertThat(((Number) row[0]).longValue()).isEqualTo(0L);
        assertThat(((Number) row[1]).longValue()).isEqualTo(0L);
        assertThat(((Number) row[2]).longValue()).isEqualTo(0L);
    }

    @Test
    void findAllByIdWithEventTeamPackage_skipsMissingIds() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team team = em.persist(Team.builder().name("Bandits").build());
        EventRegistration reg = em.persist(EventRegistration.builder()
                .event(event)
                .team(team)
                .build());
        em.flush();
        em.clear();

        List<EventRegistration> found = repository.findAllByIdWithEventTeamPackage(
                List.of(reg.getId(), Long.MAX_VALUE));

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getId()).isEqualTo(reg.getId());
    }

    // ========== findByTeamIdWithPayment (#846) ==========

    /**
     * Validates the coach registration list query (issue #846). The query
     * must LEFT JOIN FETCH the payment association so the coach dashboard can
     * render per-row payment status badges without triggering N+1 SELECT
     * statements.
     *
     * <p>Two registrations: one with a linked Payment, one without.  After
     * {@code em.clear()} the session cache is gone, so any lazy-load of
     * {@code payment} would fire an extra SELECT — asserting
     * {@link Hibernate#isInitialized} proves the JOIN FETCH actually ran.
     */
    @Test
    void findByTeamIdWithPayment_hydratesPaymentAssociation() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        Team team = em.persist(Team.builder().name("Bandits").build());

        // Registration WITH a linked payment — user required by Payment.user FK.
        User user = em.persist(User.builder()
                .email("payer@test.com")
                .passwordHash("x")
                .build());
        Payment payment = em.persist(Payment.builder()
                .user(user)
                .amountCents(50000)
                .currency("CAD")
                .status("COMPLETED")
                .paymentType("TEAM_ENTRY")
                .build());
        EventRegistration regWithPayment = em.persist(EventRegistration.builder()
                .event(event)
                .team(team)
                .payment(payment)
                .paymentStatus("PAID")
                .build());

        // Registration WITHOUT a linked payment.
        EventRegistration regNoPayment = em.persist(EventRegistration.builder()
                .event(event)
                .team(team)
                .paymentStatus("UNPAID")
                .build());

        em.flush();
        em.clear(); // evict L1 cache so lazy loads would fire if JOIN FETCH is missing

        List<EventRegistration> found = repository.findByTeamIdWithPayment(team.getId());

        assertThat(found).hasSize(2);

        EventRegistration withPayment = found.stream()
                .filter(r -> r.getId().equals(regWithPayment.getId()))
                .findFirst().orElseThrow();
        EventRegistration noPayment = found.stream()
                .filter(r -> r.getId().equals(regNoPayment.getId()))
                .findFirst().orElseThrow();

        // The payment proxy must be initialised — not merely resolvable (lazy would be too).
        assertThat(Hibernate.isInitialized(withPayment.getPayment()))
                .as("payment must be eagerly fetched by LEFT JOIN FETCH — "
                        + "N+1 check: asserting isInitialized, not field access")
                .isTrue();
        assertThat(withPayment.getPayment()).isNotNull();
        assertThat(withPayment.getPayment().getAmountCents()).isEqualTo(50000);

        // Null payment: proxy should be null (LEFT JOIN returned no row).
        assertThat(Hibernate.isInitialized(noPayment.getPayment()))
                .as("null payment is also 'initialized' — Hibernate.isInitialized(null) == true")
                .isTrue();
        assertThat(noPayment.getPayment()).isNull();
    }

    @Test
    void findByTeamIdWithPayment_returnsEmptyForUnknownTeam() {
        assertThat(repository.findByTeamIdWithPayment(Long.MAX_VALUE)).isEmpty();
    }
}
