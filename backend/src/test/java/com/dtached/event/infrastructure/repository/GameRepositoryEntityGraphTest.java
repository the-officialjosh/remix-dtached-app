package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.team.domain.entity.Team;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link DataJpaTest} for {@link GameRepository} eager-fetch contracts.
 *
 * <p>The four repository methods here all carry
 * {@code @EntityGraph(attributePaths = {"homeTeam", "awayTeam", "event",
 * "division", "fieldEntity"})} — equivalent in intent to {@code JOIN FETCH}
 * on a custom {@code @Query}. Schedule / admin screens read
 * {@code game.getHomeTeam().getName()} and friends outside the Hibernate
 * session, so a dropped attribute path silently degrades to either N+1
 * queries or a {@link org.hibernate.LazyInitializationException}.
 *
 * <p>Assertions use {@link Hibernate#isInitialized} because
 * {@code @DataJpaTest} wraps each method in an open transaction; simply
 * reading the association would transparently resolve it via an extra
 * SELECT, masking a missing attribute path. Canonical pattern: see
 * {@link com.dtached.registration.infrastructure.repository.EventRegistrationRepositoryTest}.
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
class GameRepositoryEntityGraphTest {

    @Autowired private TestEntityManager em;
    @Autowired private GameRepository repository;

    /** Persists the full graph Games depend on and returns a ready-to-save Game builder. */
    private Game.GameBuilder<?, ?> seedGameGraph(String type, String status) {
        TournamentEvent event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
        EventDivision division = em.persist(EventDivision.builder()
                .event(event)
                .name("U12")
                .build());
        Field field = em.persist(Field.builder()
                .name("Field 1")
                .event(event)
                .build());
        Team home = em.persist(Team.builder().name("Bandits").build());
        Team away = em.persist(Team.builder().name("Ravens").build());

        return Game.builder()
                .homeTeam(home)
                .awayTeam(away)
                .event(event)
                .division(division)
                .fieldEntity(field)
                .type(type)
                .status(status)
                .startTime(LocalDateTime.now());
    }

    /** Asserts every attributePath on the {@code @EntityGraph} is eager-loaded. */
    private void assertFullyHydrated(Game game) {
        assertThat(Hibernate.isInitialized(game.getHomeTeam()))
                .as("homeTeam must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(game.getAwayTeam()))
                .as("awayTeam must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(game.getEvent()))
                .as("event must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(game.getDivision()))
                .as("division must be eager-fetched by @EntityGraph").isTrue();
        assertThat(Hibernate.isInitialized(game.getFieldEntity()))
                .as("fieldEntity must be eager-fetched by @EntityGraph").isTrue();
    }

    // ───────────── findByType ─────────────

    @Test
    void findByType_hydratesAllAttributePaths() {
        em.persist(seedGameGraph("7v7", "scheduled").build());

        em.flush();
        em.clear(); // Evict — forces the repository query to load fresh.

        List<Game> results = repository.findByType("7v7");

        assertThat(results).hasSize(1);
        assertFullyHydrated(results.get(0));
    }

    @Test
    void findByType_filtersByTypeAndExcludesOthers() {
        em.persist(seedGameGraph("7v7", "scheduled").build());
        em.persist(seedGameGraph("5v5", "scheduled").build());

        em.flush();
        em.clear();

        List<Game> results = repository.findByType("7v7");

        assertThat(results)
                .as("findByType must return only rows with matching type")
                .hasSize(1)
                .allMatch(g -> "7v7".equals(g.getType()));
    }

    // ───────────── findByStatus ─────────────

    @Test
    void findByStatus_hydratesAllAttributePaths() {
        em.persist(seedGameGraph("7v7", "live").build());

        em.flush();
        em.clear();

        List<Game> results = repository.findByStatus("live");

        assertThat(results).hasSize(1);
        assertFullyHydrated(results.get(0));
    }

    @Test
    void findByStatus_filtersByStatusAndExcludesOthers() {
        em.persist(seedGameGraph("7v7", "live").build());
        em.persist(seedGameGraph("7v7", "final").build());

        em.flush();
        em.clear();

        List<Game> results = repository.findByStatus("live");

        assertThat(results)
                .as("findByStatus must return only rows with matching status")
                .hasSize(1)
                .allMatch(g -> "live".equals(g.getStatus()));
    }

    // ───────────── findByTypeAndStatus ─────────────

    @Test
    void findByTypeAndStatus_hydratesAllAttributePaths() {
        em.persist(seedGameGraph("7v7", "scheduled").build());

        em.flush();
        em.clear();

        List<Game> results = repository.findByTypeAndStatus("7v7", "scheduled");

        assertThat(results).hasSize(1);
        assertFullyHydrated(results.get(0));
    }

    @Test
    void findByTypeAndStatus_requiresBothFiltersToMatch() {
        em.persist(seedGameGraph("7v7", "scheduled").build()); // matches
        em.persist(seedGameGraph("7v7", "final").build());     // wrong status
        em.persist(seedGameGraph("5v5", "scheduled").build()); // wrong type

        em.flush();
        em.clear();

        List<Game> results = repository.findByTypeAndStatus("7v7", "scheduled");

        assertThat(results)
                .as("findByTypeAndStatus must require both filters to match")
                .hasSize(1)
                .allMatch(g -> "7v7".equals(g.getType()) && "scheduled".equals(g.getStatus()));
    }

    // ───────────── findByHomeTeamIdOrAwayTeamId ─────────────

    @Test
    void findByHomeTeamIdOrAwayTeamId_hydratesAllAttributePaths() {
        Game game = em.persist(seedGameGraph("7v7", "scheduled").build());
        Long homeTeamId = game.getHomeTeam().getId();

        em.flush();
        em.clear();

        List<Game> results = repository.findByHomeTeamIdOrAwayTeamId(homeTeamId, homeTeamId);

        assertThat(results).hasSize(1);
        assertFullyHydrated(results.get(0));
    }

    @Test
    void findByHomeTeamIdOrAwayTeamId_matchesHomeOrAwaySide() {
        // Seed two independent graphs so the teams don't collide.
        Game g1 = em.persist(seedGameGraph("7v7", "scheduled").build());
        Game g2 = em.persist(seedGameGraph("7v7", "scheduled").build());

        Long g1HomeId = g1.getHomeTeam().getId();
        Long g2AwayId = g2.getAwayTeam().getId();

        em.flush();
        em.clear();

        // Querying g1's home team id must return g1; querying g2's away team id
        // must return g2 — the OR clause must check both sides of the match.
        List<Game> homeMatch = repository.findByHomeTeamIdOrAwayTeamId(g1HomeId, -1L);
        List<Game> awayMatch = repository.findByHomeTeamIdOrAwayTeamId(-1L, g2AwayId);

        assertThat(homeMatch)
                .as("query must match on home_team_id").hasSize(1)
                .extracting(Game::getId).containsExactly(g1.getId());
        assertThat(awayMatch)
                .as("query must match on away_team_id").hasSize(1)
                .extracting(Game::getId).containsExactly(g2.getId());
    }
}
