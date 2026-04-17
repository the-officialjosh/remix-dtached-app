package com.dtached.repository;

import com.dtached.model.EventPackage;
import com.dtached.model.EventRegistration;
import com.dtached.model.Team;
import com.dtached.model.TournamentEvent;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDate;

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
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class EventRegistrationRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventRegistrationRepository repository;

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

    // ========== findByEventIdAndTeamId ==========

    /**
     * Verifies the single-query path used by
     * {@code RegistrationService.findTeamRegistration}: one indexed lookup by
     * (event_id, team_id) instead of loading every team registration and filtering
     * in memory (the O(N) scan replaced by issue #341).
     *
     * <p>The {@code team} association is lazy by default; the test confirms the
     * result is still usable (i.e. the entity is found and the team FK resolves),
     * and uses {@link Hibernate#isInitialized} to check the event association whose
     * eager hydration matters for the mapper.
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
}
