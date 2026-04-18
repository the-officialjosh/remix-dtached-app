package com.dtached.team.infrastructure.repository;

import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.TestPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import com.dtached.team.infrastructure.repository.TeamRepository;

/**
 * {@link DataJpaTest} for {@link TeamRepository}.
 *
 * <p>Validates that {@link TeamRepository#findApprovedTeamsWithNoPlayers()}
 * correctly filters by APPROVED status and NOT EXISTS player subquery.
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
class TeamRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private TeamRepository repository;

    @Test
    void findApprovedTeamsWithNoPlayers_returnsTeamsWithoutPlayers() {
        Team team1 = em.persist(Team.builder()
                .name("Team One")
                .status("APPROVED")
                .build());
        Team team2 = em.persist(Team.builder()
                .name("Team Two")
                .status("APPROVED")
                .build());

        // Add a player to team1
        em.persist(Player.builder()
                .firstName("John")
                .lastName("Doe")
                .team(team1)
                .build());

        em.flush();
        em.clear();

        List<Team> result = repository.findApprovedTeamsWithNoPlayers();

        assertThat(result)
                .as("should return only team2 (team1 has a player)")
                .hasSize(1)
                .extracting("name")
                .containsExactly("Team Two");
    }

    @Test
    void findApprovedTeamsWithNoPlayers_excludesNonApproved() {
        // Create a PENDING team with no players
        em.persist(Team.builder()
                .name("Pending Team")
                .status("PENDING")
                .build());

        em.flush();
        em.clear();

        List<Team> result = repository.findApprovedTeamsWithNoPlayers();

        assertThat(result)
                .as("should exclude teams with non-APPROVED status")
                .isEmpty();
    }

    @Test
    void findApprovedTeamsWithNoPlayers_returnsEmptyWhenAllHavePlayers() {
        Team approvedTeam = em.persist(Team.builder()
                .name("Approved Team")
                .status("APPROVED")
                .build());

        // Add a player to the APPROVED team
        em.persist(Player.builder()
                .firstName("Jane")
                .lastName("Smith")
                .team(approvedTeam)
                .build());

        em.flush();
        em.clear();

        List<Team> result = repository.findApprovedTeamsWithNoPlayers();

        assertThat(result)
                .as("should return empty when all APPROVED teams have players")
                .isEmpty();
    }
}
