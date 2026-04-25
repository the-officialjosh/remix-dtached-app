package com.dtached.event.infrastructure.repository;

import com.dtached.event.domain.entity.Award;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.AwardType;
import com.dtached.player.domain.entity.Player;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link AwardRepository} custom queries (E.10 / #835).
 *
 * <p>Hibernate creates the schema from entities so the partial unique index
 * defined in V117 is NOT enforced here — the duplicate-active-award path is
 * covered at the service layer where we translate the
 * {@code DataIntegrityViolationException}.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class AwardRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private AwardRepository awardRepository;

    @Test
    void findByEventIdHydrated_eagerlyFetchesPlayerTeamGameDivision() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team team = em.persist(Team.builder().name("Bandits").build());
        Player player = persistPlayer(team, "Alice");
        Game game = persistGame(event, team, team);
        em.persist(Award.builder()
                .event(event).player(player).team(team).game(game)
                .awardType(AwardType.GAME_MVP)
                .awardedAt(LocalDateTime.now())
                .build());
        em.flush(); em.clear();

        List<Award> rows = awardRepository.findByEventIdHydrated(event.getId());

        assertThat(rows).hasSize(1);
        Award row = rows.get(0);
        assertThat(Hibernate.isInitialized(row.getPlayer())).isTrue();
        assertThat(Hibernate.isInitialized(row.getTeam())).isTrue();
        assertThat(Hibernate.isInitialized(row.getGame())).isTrue();
        assertThat(row.getAwardType()).isEqualTo(AwardType.GAME_MVP);
    }

    @Test
    void findByPlayerIdHydrated_returnsAwardsAcrossEvents() {
        TournamentEvent eventA = persistEvent("Spring Cup");
        TournamentEvent eventB = persistEvent("Fall Cup");
        Team team = em.persist(Team.builder().name("Bandits").build());
        Player player = persistPlayer(team, "Alice");
        em.persist(Award.builder().event(eventA).player(player).team(team)
                .awardType(AwardType.EVENT_MVP).awardedAt(LocalDateTime.now()).build());
        em.persist(Award.builder().event(eventB).player(player).team(team)
                .awardType(AwardType.OFFENSIVE_MVP).awardedAt(LocalDateTime.now()).build());
        em.flush(); em.clear();

        List<Award> rows = awardRepository.findByPlayerIdHydrated(player.getId());

        assertThat(rows).hasSize(2);
        assertThat(Hibernate.isInitialized(rows.get(0).getEvent())).isTrue();
    }

    @Test
    void findByEventIdAndAwardTypeAndPlayerId_returnsMatchingRow() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team team = em.persist(Team.builder().name("Bandits").build());
        Player player = persistPlayer(team, "Alice");
        em.persist(Award.builder().event(event).player(player).team(team)
                .awardType(AwardType.EVENT_MVP).awardedAt(LocalDateTime.now()).build());
        em.flush(); em.clear();

        Optional<Award> hit = awardRepository.findByEventIdAndAwardTypeAndPlayerId(
                event.getId(), AwardType.EVENT_MVP, player.getId());
        Optional<Award> miss = awardRepository.findByEventIdAndAwardTypeAndPlayerId(
                event.getId(), AwardType.OFFENSIVE_MVP, player.getId());

        assertThat(hit).isPresent();
        assertThat(miss).isEmpty();
    }

    @Test
    void softDeletedAwards_excludedByFinder() {
        TournamentEvent event = persistEvent("Spring Cup");
        Team team = em.persist(Team.builder().name("Bandits").build());
        Player player = persistPlayer(team, "Alice");
        Award a = em.persist(Award.builder().event(event).player(player).team(team)
                .awardType(AwardType.EVENT_MVP).awardedAt(LocalDateTime.now()).build());
        a.setDeletedAt(LocalDateTime.now());
        em.persist(a);
        em.flush(); em.clear();

        assertThat(awardRepository.findByEventIdHydrated(event.getId())).isEmpty();
    }

    private TournamentEvent persistEvent(String name) {
        return em.persist(TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.now().plusDays(7))
                .endDate(LocalDate.now().plusDays(8))
                .build());
    }

    private Game persistGame(TournamentEvent event, Team home, Team away) {
        return em.persist(Game.builder().event(event).homeTeam(home).awayTeam(away).build());
    }

    private Player persistPlayer(Team team, String first) {
        return em.persist(Player.builder().firstName(first).lastName("Player").team(team).build());
    }
}
