package com.dtached.player.infrastructure.repository;

import com.dtached.player.domain.entity.Player;
import com.dtached.player.domain.entity.PlayerInterest;
import com.dtached.team.domain.entity.Team;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Validates {@link PlayerInterestRepository} queries.
 *
 * <p>Lazy-fetch contract: after the EAGER → LAZY change (issue #224), a plain
 * {@code findById} must NOT initialise the {@code team} or {@code player} proxies.
 * Assertions use {@link Hibernate#isInitialized} because {@code @DataJpaTest}
 * keeps the session open — reading the association value would transparently
 * resolve the proxy, masking a missing LAZY annotation.
 *
 * <p>JOIN FETCH contract: every repository method that is consumed outside a
 * transaction (or feeds a DTO mapper) must carry a {@code JOIN FETCH} clause so
 * callers never hit a {@link org.hibernate.LazyInitializationException}.
 *
 * <p>Correctness contract: findMutualMatches() identifies mutual player-team
 * interests where both directions exist for the same team+player pair, both
 * with PENDING status.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PlayerInterestRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private PlayerInterestRepository repository;

    @Test
    void findMutualMatches_returnsBothDirectionsWhenMutual() {
        // Create a team and player
        Team team = em.persist(Team.builder()
                .name("Phoenix Squad")
                .build());
        Player player = em.persist(Player.builder()
                .firstName("John")
                .lastName("Doe")
                .build());

        // Create mutual interests: one TEAM_TO_PLAYER, one PLAYER_TO_TEAM
        PlayerInterest teamToPlayer = em.persist(PlayerInterest.builder()
                .team(team)
                .player(player)
                .direction("TEAM_TO_PLAYER")
                .status("PENDING")
                .build());
        PlayerInterest playerToTeam = em.persist(PlayerInterest.builder()
                .team(team)
                .player(player)
                .direction("PLAYER_TO_TEAM")
                .status("PENDING")
                .build());

        em.flush();
        em.clear();

        List<PlayerInterest> mutual = repository.findMutualMatches();

        // Should return both directions (team→player and player→team)
        assertThat(mutual).hasSize(2);
        assertThat(mutual).containsExactlyInAnyOrder(teamToPlayer, playerToTeam);
    }

    @Test
    void findMutualMatches_excludesNonMutual() {
        // Create a team and player
        Team team = em.persist(Team.builder()
                .name("Titans")
                .build());
        Player player = em.persist(Player.builder()
                .firstName("Jane")
                .lastName("Smith")
                .build());

        // Create only one direction (non-mutual)
        em.persist(PlayerInterest.builder()
                .team(team)
                .player(player)
                .direction("TEAM_TO_PLAYER")
                .status("PENDING")
                .build());

        em.flush();
        em.clear();

        List<PlayerInterest> mutual = repository.findMutualMatches();

        // Should be empty since there's no mutual interest
        assertThat(mutual).isEmpty();
    }

    @Test
    void findMutualMatches_excludesNonPendingStatus() {
        // Create a team and player
        Team team = em.persist(Team.builder()
                .name("Warriors")
                .build());
        Player player = em.persist(Player.builder()
                .firstName("Mike")
                .lastName("Johnson")
                .build());

        // Create mutual interests, but one is MATCHED (not PENDING)
        em.persist(PlayerInterest.builder()
                .team(team)
                .player(player)
                .direction("TEAM_TO_PLAYER")
                .status("PENDING")
                .build());
        em.persist(PlayerInterest.builder()
                .team(team)
                .player(player)
                .direction("PLAYER_TO_TEAM")
                .status("MATCHED")  // Not PENDING
                .build());

        em.flush();
        em.clear();

        List<PlayerInterest> mutual = repository.findMutualMatches();

        // Should be empty because both must be PENDING
        assertThat(mutual).isEmpty();
    }

    // ─── Lazy-fetch contract ──────────────────────────────────────────────────

    @Test
    void findById_doesNotInitialiseTeamOrPlayerProxy() {
        Team team = em.persist(Team.builder().name("Stealth").build());
        Player player = em.persist(Player.builder()
                .firstName("Lisa").lastName("Ray").build());
        PlayerInterest interest = em.persist(PlayerInterest.builder()
                .team(team).player(player)
                .direction("TEAM_TO_PLAYER").status("PENDING")
                .build());

        em.flush();
        em.clear();

        PlayerInterest found = repository.findById(interest.getId()).orElseThrow();

        assertThat(Hibernate.isInitialized(found.getTeam()))
                .as("team proxy must NOT be initialised — FetchType must be LAZY")
                .isFalse();
        assertThat(Hibernate.isInitialized(found.getPlayer()))
                .as("player proxy must NOT be initialised — FetchType must be LAZY")
                .isFalse();
    }

    // ─── JOIN FETCH hydration contract ───────────────────────────────────────

    @Test
    void findByStatus_hydratesTeamAndPlayer() {
        Team team = em.persist(Team.builder().name("Cobras").build());
        Player player = em.persist(Player.builder()
                .firstName("Sam").lastName("Park").build());
        em.persist(PlayerInterest.builder()
                .team(team).player(player)
                .direction("TEAM_TO_PLAYER").status("MATCHED")
                .build());

        em.flush();
        em.clear();

        List<PlayerInterest> results = repository.findByStatus("MATCHED");

        assertThat(results).hasSize(1);
        assertThat(Hibernate.isInitialized(results.get(0).getTeam()))
                .as("findByStatus must JOIN FETCH team so DTO mapper can read it outside transaction")
                .isTrue();
        assertThat(Hibernate.isInitialized(results.get(0).getPlayer()))
                .as("findByStatus must JOIN FETCH player so DTO mapper can read it outside transaction")
                .isTrue();
    }

    @Test
    void findByPlayerId_hydratesTeamAndPlayer() {
        Team team = em.persist(Team.builder().name("Ravens").build());
        Player player = em.persist(Player.builder()
                .firstName("Tia").lastName("Moss").build());
        em.persist(PlayerInterest.builder()
                .team(team).player(player)
                .direction("PLAYER_TO_TEAM").status("PENDING")
                .build());

        em.flush();
        em.clear();

        List<PlayerInterest> results = repository.findByPlayerId(player.getId());

        assertThat(results).hasSize(1);
        assertThat(Hibernate.isInitialized(results.get(0).getTeam()))
                .as("findByPlayerId must JOIN FETCH team")
                .isTrue();
        assertThat(Hibernate.isInitialized(results.get(0).getPlayer()))
                .as("findByPlayerId must JOIN FETCH player")
                .isTrue();
    }

    @Test
    void findByTeamId_hydratesTeamAndPlayer() {
        Team team = em.persist(Team.builder().name("Falcons").build());
        Player player = em.persist(Player.builder()
                .firstName("Kai").lastName("Lee").build());
        em.persist(PlayerInterest.builder()
                .team(team).player(player)
                .direction("TEAM_TO_PLAYER").status("PENDING")
                .build());

        em.flush();
        em.clear();

        List<PlayerInterest> results = repository.findByTeamId(team.getId());

        assertThat(results).hasSize(1);
        assertThat(Hibernate.isInitialized(results.get(0).getTeam()))
                .as("findByTeamId must JOIN FETCH team")
                .isTrue();
        assertThat(Hibernate.isInitialized(results.get(0).getPlayer()))
                .as("findByTeamId must JOIN FETCH player")
                .isTrue();
    }

    @Test
    void findMutualMatches_hydratesTeamAndPlayer() {
        Team team = em.persist(Team.builder().name("Eagles").build());
        Player player = em.persist(Player.builder()
                .firstName("Dev").lastName("Singh").build());
        em.persist(PlayerInterest.builder()
                .team(team).player(player)
                .direction("TEAM_TO_PLAYER").status("PENDING")
                .build());
        em.persist(PlayerInterest.builder()
                .team(team).player(player)
                .direction("PLAYER_TO_TEAM").status("PENDING")
                .build());

        em.flush();
        em.clear();

        List<PlayerInterest> mutual = repository.findMutualMatches();

        assertThat(mutual).hasSize(2);
        mutual.forEach(pi -> {
            assertThat(Hibernate.isInitialized(pi.getTeam()))
                    .as("findMutualMatches must JOIN FETCH team")
                    .isTrue();
            assertThat(Hibernate.isInitialized(pi.getPlayer()))
                    .as("findMutualMatches must JOIN FETCH player")
                    .isTrue();
        });
    }
}
