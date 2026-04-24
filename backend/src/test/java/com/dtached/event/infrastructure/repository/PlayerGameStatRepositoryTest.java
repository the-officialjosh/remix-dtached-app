package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.PlayerGameStat;
import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.StatAggregateType;
import com.dtached.event.domain.enums.StatSide;
import com.dtached.event.domain.enums.StatSportFormat;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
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
 * Validates the custom {@code @Query} methods on
 * {@link PlayerGameStatRepository}. Runs against H2 with Flyway disabled —
 * Hibernate builds the schema from entities.
 *
 * <p>Uses {@link Hibernate#isInitialized} to assert that {@code JOIN FETCH}
 * actually hydrates the associations; reading the associations directly in a
 * {@code @DataJpaTest} would trigger a transparent lazy load and mask a
 * regression that drops the fetch clause.
 *
 * <p>References issue #746 — Tournament v2 E.2.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlayerGameStatRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private PlayerGameStatRepository repository;

    @Test
    void findByGameIdHydrated_returnsRowsWithPlayerAndStatDefinitionInitialized() {
        Fixture f = seed();
        em.flush();
        em.clear();

        List<PlayerGameStat> found = repository.findByGameIdHydrated(f.game.getId());

        assertThat(found).hasSize(2);
        PlayerGameStat first = found.get(0);
        assertThat(Hibernate.isInitialized(first.getPlayer())).isTrue();
        assertThat(Hibernate.isInitialized(first.getStatDefinition())).isTrue();
    }

    @Test
    void findByGameIdAndPlayerIdHydrated_filtersToPlayer() {
        Fixture f = seed();
        em.flush();
        em.clear();

        List<PlayerGameStat> found = repository.findByGameIdAndPlayerIdHydrated(
                f.game.getId(), f.player1.getId());

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getPlayer().getId()).isEqualTo(f.player1.getId());
    }

    @Test
    void sumByEvent_aggregatesValuesPerPlayerAndStatDefinition() {
        Fixture f = seed();
        em.persist(PlayerGameStat.builder()
                .game(f.game)
                .player(f.player1)
                .statDefinition(f.passingTd)
                .value(2)
                .build());
        em.flush();
        em.clear();

        List<Object[]> rows = repository.sumByEvent(f.event.getId());

        assertThat(rows).isNotEmpty();
        // player1 has two passing TD rows: value=1 and value=2 → sum 3
        boolean hasPlayer1PassingTdSumOfThree = rows.stream().anyMatch(r ->
                r[0].equals(f.player1.getId())
                && r[1].equals(f.passingTd.getId())
                && ((Number) r[2]).longValue() == 3L);
        assertThat(hasPlayer1PassingTdSumOfThree).isTrue();
    }

    private Fixture seed() {
        Fixture f = new Fixture();
        f.event = em.persist(TournamentEvent.builder()
                .name("Spring Cup")
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusDays(1))
                .build());
        f.home = em.persist(Team.builder().name("Bandits").build());
        f.away = em.persist(Team.builder().name("Outlaws").build());
        f.game = em.persist(Game.builder()
                .homeTeam(f.home)
                .awayTeam(f.away)
                .event(f.event)
                .type("7v7")
                .status("FINAL")
                .build());
        f.player1 = em.persist(Player.builder()
                .firstName("Ava").lastName("One")
                .build());
        f.player2 = em.persist(Player.builder()
                .firstName("Ben").lastName("Two")
                .build());
        f.passingTd = em.persist(StatDefinition.builder()
                .code("7v7_passing_td")
                .label("Passing TD")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.OFFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());
        f.sack = em.persist(StatDefinition.builder()
                .code("7v7_sack")
                .label("Sack")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.DEFENSIVE)
                .aggregateType(StatAggregateType.SUM)
                .build());
        em.persist(PlayerGameStat.builder()
                .game(f.game).player(f.player1).statDefinition(f.passingTd).value(1).build());
        em.persist(PlayerGameStat.builder()
                .game(f.game).player(f.player2).statDefinition(f.sack).value(1).build());
        return f;
    }

    private static class Fixture {
        TournamentEvent event;
        Team home, away;
        Game game;
        Player player1, player2;
        StatDefinition passingTd, sack;
    }
}
