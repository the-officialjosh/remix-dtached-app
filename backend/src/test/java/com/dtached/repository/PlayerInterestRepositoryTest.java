package com.dtached.repository;

import com.dtached.model.Player;
import com.dtached.model.PlayerInterest;
import com.dtached.model.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Validates {@link PlayerInterestRepository#findMutualMatches()} custom JPQL query.
 *
 * <p>The findMutualMatches() query identifies mutual player-team interests where both
 * directions exist for the same team+player pair, both with PENDING status. This test
 * covers three scenarios:
 * <ul>
 *   <li>Mutual match (both directions, both PENDING) — should be returned</li>
 *   <li>Non-mutual (single direction) — should not be returned</li>
 *   <li>Mutual but non-pending (one direction not PENDING) — should not be returned</li>
 * </ul>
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
}
