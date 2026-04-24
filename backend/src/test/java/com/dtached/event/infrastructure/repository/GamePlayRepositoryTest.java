package com.dtached.event.infrastructure.repository;

import com.dtached.auth.domain.entity.User;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GamePlay;
import com.dtached.event.domain.enums.PlayType;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Plan C.9 / #777 — verifies the derived-query contracts on
 * {@link GamePlayRepository}. Flyway is disabled so Hibernate can
 * build the schema from entities against H2.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GamePlayRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private GamePlayRepository repository;

    @Test
    void findByGameIdOrderByCreatedAtAsc_returnsPlaysInCreationOrder() {
        User user = em.persist(User.builder().email("scorer@test").build());
        Team home = em.persist(Team.builder().name("Red Hawks").build());
        Team away = em.persist(Team.builder().name("Blue Jays").build());
        Game game = em.persist(Game.builder().homeTeam(home).awayTeam(away).build());

        GamePlay first = repository.save(GamePlay.builder()
                .game(game).team(home).playType(PlayType.TD)
                .period(1).clockSeconds(1180)
                .homeScoreAfter(6).awayScoreAfter(0)
                .createdByUser(user).build());
        GamePlay second = repository.save(GamePlay.builder()
                .game(game).team(home).playType(PlayType.PAT_1)
                .period(1).clockSeconds(1175)
                .homeScoreAfter(7).awayScoreAfter(0)
                .createdByUser(user).build());

        List<GamePlay> plays = repository.findByGameIdOrderByCreatedAtAsc(game.getId());

        assertThat(plays).extracting(GamePlay::getId)
                .containsExactly(first.getId(), second.getId());
    }

    @Test
    void findByGameIdAndPeriod_filtersToSinglePeriodNewestFirst() {
        User user = em.persist(User.builder().email("scorer@test").build());
        Team home = em.persist(Team.builder().name("Home").build());
        Team away = em.persist(Team.builder().name("Away").build());
        Game game = em.persist(Game.builder().homeTeam(home).awayTeam(away).build());

        repository.save(GamePlay.builder()
                .game(game).team(home).playType(PlayType.TD)
                .period(1).clockSeconds(900)
                .homeScoreAfter(6).awayScoreAfter(0)
                .createdByUser(user).build());
        GamePlay periodTwo = repository.save(GamePlay.builder()
                .game(game).team(away).playType(PlayType.TD)
                .period(2).clockSeconds(600)
                .homeScoreAfter(6).awayScoreAfter(6)
                .createdByUser(user).build());

        List<GamePlay> plays = repository.findByGameIdAndPeriodOrderByCreatedAtDesc(
                game.getId(), 2);

        assertThat(plays).hasSize(1);
        assertThat(plays.get(0).getId()).isEqualTo(periodTwo.getId());
    }
}
