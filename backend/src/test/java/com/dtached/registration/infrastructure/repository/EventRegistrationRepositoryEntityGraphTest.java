package com.dtached.registration.infrastructure.repository;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventPackage;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.team.domain.entity.Team;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} for {@link EventRegistrationRepository} eager-fetch contracts.
 *
 * <p>Three methods here carry {@code @EntityGraph} — equivalent in intent
 * to {@code JOIN FETCH} on a custom {@code @Query}:
 * <ul>
 *   <li>{@code findByEventId} — paths: event, team, division, selectedPackage</li>
 *   <li>{@code findByTeamId} — paths: event, division, selectedPackage (no team since it's the filter)</li>
 *   <li>{@code findByEventIdAndStatus} — paths: event, team, division, selectedPackage</li>
 * </ul>
 *
 * <p>Callers (checkout, roster list, admin registrations grid) read these
 * associations outside the Hibernate session; a dropped {@code attributePath}
 * silently degrades to N+1 queries or throws
 * {@link org.hibernate.LazyInitializationException}. Assertions use
 * {@link Hibernate#isInitialized} because {@code @DataJpaTest} wraps each
 * method in an open transaction; simply reading the association would
 * transparently resolve it via an extra SELECT and mask a dropped path.
 *
 * <p>The JOIN FETCH counterparts ({@code findByIdWithEventTeamPackage},
 * {@code findAllByIdWithEventTeamPackage}) are covered by
 * {@link EventRegistrationRepositoryTest}; this file is the complementary
 * coverage for the {@code @EntityGraph} flavours.
 *
 * <p>Flyway is disabled via {@code @TestPropertySource} so Hibernate can
 * build the schema from entities against H2 — production migrations use
 * PostgreSQL-only syntax that H2 rejects.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EventRegistrationRepositoryEntityGraphTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventRegistrationRepository repository;

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private EventDivision persistDivision(TournamentEvent event, String name) {
        return em.persist(EventDivision.builder()
                .event(event)
                .name(name)
                .build());
    }

    private EventPackage persistPackage(TournamentEvent event, String name) {
        return em.persist(EventPackage.builder()
                .event(event)
                .name(name)
                .price(new BigDecimal("100.00"))
                .build());
    }

    private Team persistTeam(String name) {
        return em.persist(Team.builder().name(name).build());
    }

    // ───────────── findByEventId ─────────────

    @Test
    void findByEventId_hydratesEventTeamDivisionPackage() {
        TournamentEvent event = persistEvent("Spring Cup");
        EventDivision division = persistDivision(event, "U12");
        EventPackage pkg = persistPackage(event, "Standard");
        Team team = persistTeam("Bandits");
        em.persist(EventRegistration.builder()
                .event(event)
                .team(team)
                .division(division)
                .selectedPackage(pkg)
                .build());

        em.flush();
        em.clear();

        List<EventRegistration> results = repository.findByEventId(event.getId());

        assertThat(results).hasSize(1);
        EventRegistration reg = results.get(0);
        assertThat(Hibernate.isInitialized(reg.getEvent()))
                .as("event must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(reg.getTeam()))
                .as("team must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(reg.getDivision()))
                .as("division must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(reg.getSelectedPackage()))
                .as("selectedPackage must be eager-fetched by @EntityGraph").isTrue();
    }

    @Test
    void findByEventId_returnsOnlyRegistrationsForGivenEvent() {
        TournamentEvent event1 = persistEvent("Spring Cup");
        TournamentEvent event2 = persistEvent("Fall Classic");
        Team team = persistTeam("Bandits");

        EventRegistration r1 = em.persist(EventRegistration.builder()
                .event(event1).team(team).build());
        em.persist(EventRegistration.builder()
                .event(event2).team(team).build());

        em.flush();
        em.clear();

        List<EventRegistration> results = repository.findByEventId(event1.getId());

        assertThat(results)
                .as("findByEventId must only return rows for the requested event")
                .hasSize(1)
                .extracting(EventRegistration::getId)
                .containsExactly(r1.getId());
    }

    // ───────────── findByTeamId ─────────────

    @Test
    void findByTeamId_hydratesEventDivisionPackage() {
        TournamentEvent event = persistEvent("Spring Cup");
        EventDivision division = persistDivision(event, "U12");
        EventPackage pkg = persistPackage(event, "Standard");
        Team team = persistTeam("Bandits");
        em.persist(EventRegistration.builder()
                .event(event)
                .team(team)
                .division(division)
                .selectedPackage(pkg)
                .build());

        em.flush();
        em.clear();

        List<EventRegistration> results = repository.findByTeamId(team.getId());

        assertThat(results).hasSize(1);
        EventRegistration reg = results.get(0);
        assertThat(Hibernate.isInitialized(reg.getEvent()))
                .as("event must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(reg.getDivision()))
                .as("division must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(reg.getSelectedPackage()))
                .as("selectedPackage must be eager-fetched by @EntityGraph").isTrue();
        // Note: team is deliberately NOT on findByTeamId's attribute path — it's
        // the filter key, so callers already hold it; this method intentionally
        // leaves reg.getTeam() lazy. We don't assert either way.
    }

    @Test
    void findByTeamId_returnsOnlyRegistrationsForGivenTeam() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team t1 = persistTeam("Bandits");
        Team t2 = persistTeam("Ravens");

        EventRegistration r1 = em.persist(EventRegistration.builder()
                .event(event).team(t1).build());
        em.persist(EventRegistration.builder()
                .event(event).team(t2).build());

        em.flush();
        em.clear();

        List<EventRegistration> results = repository.findByTeamId(t1.getId());

        assertThat(results)
                .as("findByTeamId must only return rows for the requested team")
                .hasSize(1)
                .extracting(EventRegistration::getId)
                .containsExactly(r1.getId());
    }

    // ───────────── findByEventIdAndStatus ─────────────

    @Test
    void findByEventIdAndStatus_hydratesEventTeamDivisionPackage() {
        TournamentEvent event = persistEvent("Spring Cup");
        EventDivision division = persistDivision(event, "U12");
        EventPackage pkg = persistPackage(event, "Standard");
        Team team = persistTeam("Bandits");
        em.persist(EventRegistration.builder()
                .event(event)
                .team(team)
                .division(division)
                .selectedPackage(pkg)
                .status("CONFIRMED")
                .build());

        em.flush();
        em.clear();

        List<EventRegistration> results =
                repository.findByEventIdAndStatus(event.getId(), "CONFIRMED");

        assertThat(results).hasSize(1);
        EventRegistration reg = results.get(0);
        assertThat(Hibernate.isInitialized(reg.getEvent()))
                .as("event must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(reg.getTeam()))
                .as("team must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(reg.getDivision()))
                .as("division must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(reg.getSelectedPackage()))
                .as("selectedPackage must be eager-fetched by @EntityGraph").isTrue();
    }

    @Test
    void findByEventIdAndStatus_requiresBothFiltersToMatch() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team t1 = persistTeam("Bandits");
        Team t2 = persistTeam("Ravens");

        EventRegistration match = em.persist(EventRegistration.builder()
                .event(event).team(t1).status("CONFIRMED").build());
        em.persist(EventRegistration.builder()
                .event(event).team(t2).status("PENDING").build()); // wrong status

        em.flush();
        em.clear();

        List<EventRegistration> results =
                repository.findByEventIdAndStatus(event.getId(), "CONFIRMED");

        assertThat(results)
                .as("findByEventIdAndStatus must match both event and status")
                .hasSize(1)
                .extracting(EventRegistration::getId)
                .containsExactly(match.getId());
    }
}
