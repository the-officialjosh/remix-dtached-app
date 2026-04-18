package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import com.dtached.team.domain.entity.Team;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;

/**
 * {@link DataJpaTest} for {@link GameRepository} soft-delete behavior (#237).
 *
 * <p>Validates that the {@code @SQLRestriction("deleted_at IS NULL")} on
 * {@link Game} causes default repository reads to exclude soft-deleted rows
 * while the row remains physically present in the database — the project's
 * canonical soft-delete pattern, previously applied only to User/Player/Team/
 * TournamentEvent.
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
class GameRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private GameRepository repository;

    @Test
    void softDeletedGame_isExcludedFromDefaultFindAll() {
        Team home = em.persist(Team.builder().name("Home").build());
        Team away = em.persist(Team.builder().name("Away").build());

        Game live = em.persist(Game.builder()
                .homeTeam(home).awayTeam(away)
                .startTime(LocalDateTime.now())
                .build());
        Game dead = em.persist(Game.builder()
                .homeTeam(home).awayTeam(away)
                .startTime(LocalDateTime.now())
                .build());

        em.flush();

        // Soft-delete the second game
        dead.setDeletedAt(LocalDateTime.now());
        em.persist(dead);
        em.flush();
        em.clear();

        List<Game> all = repository.findAll();

        assertThat(all)
                .as("default findAll should exclude soft-deleted games via @SQLRestriction")
                .extracting(Game::getId)
                .containsExactly(live.getId());

        // Row is physically present in DB — bypass @SQLRestriction with native query
        Query count = em.getEntityManager()
                .createNativeQuery("SELECT COUNT(*) FROM games WHERE deleted_at IS NOT NULL");
        Number softDeleted = (Number) count.getSingleResult();
        assertThat(softDeleted.longValue())
                .as("soft-deleted game row must still exist in the games table")
                .isEqualTo(1L);
    }

    @Test
    void softDeletedGame_isExcludedFromFindByStatus() {
        Team home = em.persist(Team.builder().name("Home").build());
        Team away = em.persist(Team.builder().name("Away").build());

        em.persist(Game.builder()
                .homeTeam(home).awayTeam(away)
                .status("scheduled")
                .build());
        Game dead = em.persist(Game.builder()
                .homeTeam(home).awayTeam(away)
                .status("scheduled")
                .deletedAt(LocalDateTime.now())
                .build());

        em.flush();
        em.clear();

        List<Game> scheduled = repository.findByStatus("scheduled");

        assertThat(scheduled)
                .as("findByStatus should exclude soft-deleted games")
                .hasSize(1)
                .extracting(Game::getId)
                .doesNotContain(dead.getId());
    }
}
