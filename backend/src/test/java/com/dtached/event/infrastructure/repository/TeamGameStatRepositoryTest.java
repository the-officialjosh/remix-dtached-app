package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.PlayerGameStat;
import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.domain.entity.TeamGameStat;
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
 * Slice tests for {@link TeamGameStatRepository} custom queries (E.3 / #752).
 *
 * <p>Flyway disabled per project convention — production migrations target
 * Postgres syntax that H2 rejects. Hibernate creates the schema from the
 * entities for the test session.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class TeamGameStatRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private TeamGameStatRepository teamStatRepository;
    @Autowired private PlayerGameStatRepository playerStatRepository;

    @Test
    void findByGameIdHydrated_eagerlyFetchesTeamAndStatDefinition() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team team = em.persist(Team.builder().name("Bandits").build());
        Game game = persistGame(event, team, team);
        StatDefinition def = persistStatDef("7v7_passing_td", StatAggregateType.SUM);
        em.persist(TeamGameStat.builder().game(game).team(team).statDefinition(def).value(5L).build());
        em.flush(); em.clear();

        List<TeamGameStat> rows = teamStatRepository.findByGameIdHydrated(game.getId());

        assertThat(rows).hasSize(1);
        assertThat(Hibernate.isInitialized(rows.get(0).getTeam())).isTrue();
        assertThat(Hibernate.isInitialized(rows.get(0).getStatDefinition())).isTrue();
        assertThat(rows.get(0).getValue()).isEqualTo(5L);
    }

    @Test
    void deleteByGameId_removesOnlyMatchingGameRows() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team team = em.persist(Team.builder().name("Bandits").build());
        Game gameA = persistGame(event, team, team);
        Game gameB = persistGame(event, team, team);
        StatDefinition def = persistStatDef("7v7_sack", StatAggregateType.SUM);
        em.persist(TeamGameStat.builder().game(gameA).team(team).statDefinition(def).value(3L).build());
        em.persist(TeamGameStat.builder().game(gameB).team(team).statDefinition(def).value(7L).build());
        em.flush(); em.clear();

        int deleted = teamStatRepository.deleteByGameId(gameA.getId());
        em.flush(); em.clear();

        assertThat(deleted).isEqualTo(1);
        assertThat(teamStatRepository.findByGameIdHydrated(gameA.getId())).isEmpty();
        assertThat(teamStatRepository.findByGameIdHydrated(gameB.getId())).hasSize(1);
    }

    @Test
    void sumByEventAndStatCode_sumsAcrossGamesAndOrdersDesc() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team team1 = em.persist(Team.builder().name("Bandits").build());
        Team team2 = em.persist(Team.builder().name("Tigers").build());
        Game game1 = persistGame(event, team1, team2);
        Game game2 = persistGame(event, team1, team2);
        StatDefinition def = persistStatDef("7v7_passing_td", StatAggregateType.SUM);
        em.persist(TeamGameStat.builder().game(game1).team(team1).statDefinition(def).value(2L).build());
        em.persist(TeamGameStat.builder().game(game2).team(team1).statDefinition(def).value(3L).build());
        em.persist(TeamGameStat.builder().game(game1).team(team2).statDefinition(def).value(7L).build());
        em.flush(); em.clear();

        List<Object[]> rows = teamStatRepository.sumByEventAndStatCode(event.getId(), "7v7_passing_td");
        assertThat(rows).hasSize(2);
        assertThat(((Number) rows.get(0)[2]).longValue()).isEqualTo(7L);  // Tigers
        assertThat(((Number) rows.get(1)[2]).longValue()).isEqualTo(5L);  // Bandits
    }

    @Test
    void aggregateByGameForRollup_returnsSumMaxCountPerTeamAndDef() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team team = em.persist(Team.builder().name("Bandits").build());
        Game game = persistGame(event, team, team);
        StatDefinition td = persistStatDef("7v7_passing_td", StatAggregateType.SUM);
        Player p1 = persistPlayer(team, "Alice");
        Player p2 = persistPlayer(team, "Bob");

        em.persist(PlayerGameStat.builder().game(game).player(p1).statDefinition(td).value(3).build());
        em.persist(PlayerGameStat.builder().game(game).player(p2).statDefinition(td).value(2).build());
        em.persist(PlayerGameStat.builder().game(game).player(p2).statDefinition(td).value(5).build());
        em.flush(); em.clear();

        List<Object[]> rows = playerStatRepository.aggregateByGameForRollup(game.getId());
        assertThat(rows).hasSize(1);
        Object[] r = rows.get(0);
        assertThat((Long) r[0]).isEqualTo(team.getId());
        assertThat((Long) r[1]).isEqualTo(td.getId());
        assertThat(((Number) r[2]).longValue()).as("sum").isEqualTo(10L);
        assertThat(((Number) r[3]).longValue()).as("max").isEqualTo(5L);
        assertThat(((Number) r[4]).longValue()).as("count").isEqualTo(3L);
    }

    @Test
    void aggregateByGameForRollup_skipsPlayersWithoutTeam() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team team = em.persist(Team.builder().name("Bandits").build());
        Game game = persistGame(event, team, team);
        StatDefinition td = persistStatDef("7v7_passing_td", StatAggregateType.SUM);
        Player loner = persistPlayer(null, "Loner");
        em.persist(PlayerGameStat.builder().game(game).player(loner).statDefinition(td).value(1).build());
        em.flush(); em.clear();

        assertThat(playerStatRepository.aggregateByGameForRollup(game.getId())).isEmpty();
    }

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private Game persistGame(TournamentEvent event, Team home, Team away) {
        return em.persist(Game.builder()
                .event(event)
                .homeTeam(home)
                .awayTeam(away)
                .build());
    }

    private StatDefinition persistStatDef(String code, StatAggregateType agg) {
        return em.persist(StatDefinition.builder()
                .code(code)
                .label(code)
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN)
                .side(StatSide.OFFENSIVE)
                .aggregateType(agg)
                .build());
    }

    private Player persistPlayer(Team team, String first) {
        return em.persist(Player.builder()
                .firstName(first)
                .lastName("Player")
                .team(team)
                .build());
    }
}
