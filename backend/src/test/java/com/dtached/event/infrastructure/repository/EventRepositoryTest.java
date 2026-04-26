package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.TournamentEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} for {@link EventRepository}.
 *
 * <p>Validates the custom JPQL query {@link EventRepository#findWithUpcomingDeadline}
 * filters correctly by {@code status = 'PUBLISHED'} and {@code registrationDeadline BETWEEN}
 * a date range.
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
class EventRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventRepository repository;

    @Test
    void findWithUpcomingDeadline_returnsEventsInRange() {
        LocalDate today = LocalDate.now();

        TournamentEvent withinRange = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(today.plusDays(10))
                .endDate(today.plusDays(11))
                .status("PUBLISHED")
                .registrationDeadline(today.plusDays(3))
                .build());

        TournamentEvent outOfRange = em.persist(TournamentEvent.builder()
                .name("Summer Slam")
                .startDate(today.plusDays(20))
                .endDate(today.plusDays(21))
                .status("PUBLISHED")
                .registrationDeadline(today.plusDays(10))
                .build());

        em.flush();
        em.clear();

        List<TournamentEvent> results = repository.findWithUpcomingDeadline(today, today.plusDays(7));

        assertThat(results)
                .hasSize(1)
                .extracting("id")
                .contains(withinRange.getId());
        assertThat(results)
                .noneMatch(e -> e.getId().equals(outOfRange.getId()));
    }

    @Test
    void findWithUpcomingDeadline_excludesNonPublished() {
        LocalDate today = LocalDate.now();

        TournamentEvent draftEvent = em.persist(TournamentEvent.builder()
                .name("Draft Event")
                .startDate(today.plusDays(10))
                .endDate(today.plusDays(11))
                .status("DRAFT")
                .registrationDeadline(today.plusDays(3))
                .build());

        em.flush();
        em.clear();

        List<TournamentEvent> results = repository.findWithUpcomingDeadline(today, today.plusDays(7));

        assertThat(results).isEmpty();
    }

    @Test
    void countNonArchivedEvents_excludesArchived() {
        LocalDate today = LocalDate.now();

        em.persist(TournamentEvent.builder()
                .name("Active 1").startDate(today).endDate(today.plusDays(1))
                .status("PUBLISHED").build());
        em.persist(TournamentEvent.builder()
                .name("Active 2").startDate(today).endDate(today.plusDays(1))
                .status("DRAFT").build());
        em.persist(TournamentEvent.builder()
                .name("Old Event").startDate(today.minusDays(30)).endDate(today.minusDays(29))
                .status("ARCHIVED").build());

        em.flush();
        em.clear();

        assertThat(repository.countNonArchivedEvents())
                .as("archived events must not contribute to the dashboard count")
                .isEqualTo(2L);
    }

    @Test
    void findWithUpcomingDeadline_excludesOutOfRange() {
        LocalDate today = LocalDate.now();

        TournamentEvent tooLate = em.persist(TournamentEvent.builder()
                .name("Too Late Event")
                .startDate(today.plusDays(30))
                .endDate(today.plusDays(31))
                .status("PUBLISHED")
                .registrationDeadline(today.plusDays(20))
                .build());

        em.flush();
        em.clear();

        List<TournamentEvent> results = repository.findWithUpcomingDeadline(today, today.plusDays(7));

        assertThat(results).isEmpty();
    }
}
