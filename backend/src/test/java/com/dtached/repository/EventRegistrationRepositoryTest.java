package com.dtached.repository;

import com.dtached.model.EventPackage;
import com.dtached.model.EventRegistration;
import com.dtached.model.Team;
import com.dtached.model.TournamentEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Canonical {@link DataJpaTest} example (tracks issue #338).
 *
 * <p>Validates that {@link EventRegistrationRepository#findByIdWithEventTeamPackage}
 * hydrates all JOIN FETCH associations so callers can read {@code event}, {@code team},
 * and {@code selectedPackage} outside the persistence context without
 * {@link org.hibernate.LazyInitializationException}. Future changes to the JPQL
 * (typo, renamed association, removed JOIN FETCH) will fail here instead of
 * surfacing first on the checkout hot path in production.
 *
 * <p>Uses the {@code smoke} profile because it disables Flyway and sets
 * {@code ddl-auto: create-drop} — the default test profile runs PostgreSQL-only
 * migrations that would fail against H2.
 */
@DataJpaTest
@ActiveProfiles("smoke")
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

        Optional<EventRegistration> found = repository.findByIdWithEventTeamPackage(reg.getId());

        assertThat(found).isPresent();
        EventRegistration r = found.get();
        assertThat(r.getEvent().getName()).isEqualTo("Spring Cup");
        assertThat(r.getTeam().getName()).isEqualTo("Bandits");
        assertThat(r.getSelectedPackage().getName()).isEqualTo("Standard");
    }

    @Test
    void findByIdWithEventTeamPackage_returnsEmptyForUnknownId() {
        assertThat(repository.findByIdWithEventTeamPackage(999_999L)).isEmpty();
    }
}
