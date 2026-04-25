package com.dtached.payment.infrastructure.repository;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.shared.domain.enums.TeamStaffRole;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} covering the new event-scoped {@link PaymentRepository}
 * queries added for issue #825 (coach payment dashboard):
 * <ul>
 *   <li>{@link PaymentRepository#findByEventIdViaRegistrations} — asserts JOIN
 *       FETCH hydration and cross-team isolation.</li>
 *   <li>{@link PaymentRepository#findDistinctEventIdsManagedByUser} — asserts
 *       event-scoping to teams the user manages.</li>
 * </ul>
 *
 * <p>Flyway is disabled so Hibernate builds the H2 schema from entity classes.
 * JOIN FETCH hydration is verified with {@link Hibernate#isInitialized} rather
 * than field access — inside a {@code @DataJpaTest} transaction the session is
 * still open, so a lazy read would transparently fire a SELECT and mask a
 * missing {@code JOIN FETCH}.</p>
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PaymentEventQueryRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private PaymentRepository repository;

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private User user(String email) {
        return em.persist(User.builder()
                .email(email)
                .authProvider(AuthProvider.LOCAL)
                .build());
    }

    private Team team(String name) {
        return em.persist(Team.builder().name(name).build());
    }

    private TournamentEvent event(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(10))
                .endDate(LocalDate.now().plusDays(11))
                .build());
    }

    private EventRegistration registration(TournamentEvent evt, Team t) {
        return em.persist(EventRegistration.builder()
                .event(evt)
                .team(t)
                .build());
    }

    private Payment payment(User payer, Team t, Player player, EventRegistration reg, int cents) {
        Payment p = Payment.builder()
                .user(payer)
                .team(t)
                .player(player)
                .amountCents(cents)
                .currency("CAD")
                .status("COMPLETED")
                .paymentType("TEAM_ENTRY")
                .build();
        if (reg != null) {
            p.setEventRegistrationId(reg.getId());
        }
        return em.persist(p);
    }

    private TeamStaff staff(User u, Team t) {
        return em.persist(TeamStaff.builder()
                .user(u)
                .team(t)
                .role(TeamStaffRole.HEAD_COACH)
                .build());
    }

    // ─── findByEventIdViaRegistrations ───────────────────────────────────────

    @Test
    void findByEventIdViaRegistrations_returnsPaymentsForThatEvent() {
        User payer = user("coach-a@test.com");
        Team teamA = team("Dragons");
        TournamentEvent springCup = event("Spring Cup");
        EventRegistration reg = registration(springCup, teamA);
        Payment expected = payment(payer, teamA, null, reg, 50_000);

        // Unrelated event — must NOT appear
        TournamentEvent otherEvent = event("Other Tournament");
        Team otherTeam = team("Wolves");
        EventRegistration otherReg = registration(otherEvent, otherTeam);
        payment(payer, otherTeam, null, otherReg, 30_000);

        em.flush();
        em.clear();

        List<Payment> results = repository.findByEventIdViaRegistrations(springCup.getId());

        assertThat(results)
                .as("Only Spring Cup payment should be returned")
                .hasSize(1)
                .extracting(Payment::getId)
                .containsExactly(expected.getId());
    }

    @Test
    void findByEventIdViaRegistrations_teamAssociationIsInitialized() {
        User payer = user("coach-b@test.com");
        Team t = team("Lions");
        TournamentEvent evt = event("Summer Slam");
        EventRegistration reg = registration(evt, t);
        payment(payer, t, null, reg, 50_000);

        em.flush();
        em.clear();

        List<Payment> results = repository.findByEventIdViaRegistrations(evt.getId());

        assertThat(results).hasSize(1);
        Payment p = results.get(0);

        assertThat(Hibernate.isInitialized(p.getTeam()))
                .as("team association must be JOIN-FETCHed, not lazy")
                .isTrue();
    }

    @Test
    void findByEventIdViaRegistrations_playerAssociationIsInitialized() {
        User payer = user("coach-c@test.com");
        Team t = team("Bears");
        Player pl = em.persist(Player.builder()
                .user(payer)
                .firstName("Alice")
                .lastName("Smith")
                .build());
        TournamentEvent evt = event("Fall Classic");
        EventRegistration reg = registration(evt, t);
        Payment p = payment(payer, t, pl, reg, 999);

        em.flush();
        em.clear();

        List<Payment> results = repository.findByEventIdViaRegistrations(evt.getId());

        assertThat(results).hasSize(1);

        assertThat(Hibernate.isInitialized(results.get(0).getPlayer()))
                .as("player association must be JOIN-FETCHed, not lazy")
                .isTrue();
    }

    @Test
    void findByEventIdViaRegistrations_returnsEmptyForUnknownEvent() {
        em.flush();
        em.clear();

        List<Payment> results = repository.findByEventIdViaRegistrations(9_999_999L);
        assertThat(results).isEmpty();
    }

    // ─── findDistinctEventIdsManagedByUser ───────────────────────────────────

    @Test
    void findDistinctEventIdsManagedByUser_returnsEventIdsForManagedTeams() {
        User coach = user("coach-d@test.com");
        Team managed = team("Falcons");
        Team unmanaged = team("Eagles");
        staff(coach, managed);

        TournamentEvent e1 = event("Championship 2026");
        TournamentEvent e2 = event("Qualifier 2026");
        TournamentEvent e3 = event("Open 2026"); // unmanaged team

        registration(e1, managed);
        registration(e2, managed);
        registration(e3, unmanaged);

        em.flush();
        em.clear();

        List<Long> eventIds = repository.findDistinctEventIdsManagedByUser(coach.getId());

        assertThat(eventIds)
                .as("Should include events where coach manages a registered team")
                .containsExactlyInAnyOrder(e1.getId(), e2.getId())
                .doesNotContain(e3.getId());
    }

    @Test
    void findDistinctEventIdsManagedByUser_returnsEmptyWhenNoTeams() {
        User loner = user("loner@test.com");
        em.flush();
        em.clear();

        List<Long> eventIds = repository.findDistinctEventIdsManagedByUser(loner.getId());
        assertThat(eventIds).isEmpty();
    }
}
