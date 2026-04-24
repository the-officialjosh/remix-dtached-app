package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice test for {@code EventRepository.findBySlug(String)} — the lookup that
 * backs {@code GET /api/public/events/{slug}} (Wave-2 D.1, issue #742).
 *
 * <p>Flyway is disabled so Hibernate can build the schema on H2; the
 * production Postgres-only migrations are not portable.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PublicEventRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private EventRepository repository;
    @Autowired private GameRepository gameRepository;

    @Test
    void findBySlug_returnsEventForMatchingSlug() {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .slug("spring-cup-1")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        em.flush();
        em.clear();

        Optional<TournamentEvent> found = repository.findBySlug("spring-cup-1");

        assertThat(found).isPresent();
        assertThat(found.get().getId()).isEqualTo(event.getId());
    }

    @Test
    void findBySlug_returnsEmptyForUnknownSlug() {
        assertThat(repository.findBySlug("does-not-exist")).isEmpty();
    }

    @Test
    void findByEventId_returnsOnlyEventGames() {
        TournamentEvent eventA = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .slug("spring-cup-1")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        TournamentEvent eventB = em.persist(TournamentEvent.builder()
                .name("Fall Cup")
                .slug("fall-cup-1")
                .startDate(LocalDate.now().plusDays(30))
                .endDate(LocalDate.now().plusDays(31))
                .build());

        Team home = em.persist(Team.builder().name("Home").build());
        Team away = em.persist(Team.builder().name("Away").build());

        Game gameA = em.persist(Game.builder()
                .homeTeam(home)
                .awayTeam(away)
                .event(eventA)
                .build());
        Game gameB = em.persist(Game.builder()
                .homeTeam(home)
                .awayTeam(away)
                .event(eventB)
                .build());
        em.flush();
        em.clear();

        List<Game> result = gameRepository.findByEventId(eventA.getId());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo(gameA.getId());
        assertThat(result).noneMatch(g -> g.getId().equals(gameB.getId()));
    }
}
