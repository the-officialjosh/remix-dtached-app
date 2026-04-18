package com.dtached.team.domain.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * Pure Java unit tests for the {@link Team#addPlayer(Player)} state transition.
 *
 * <p>The pre-#200 pattern in services was a three-line dance:
 * <pre>{@code
 *   team.getPlayers().add(p);
 *   p.setTeam(team);
 *   p.setStatus("ON_TEAM");
 * }</pre>
 * with every caller expected to remember each piece. This test suite verifies
 * that {@code team.addPlayer(player)} now owns the full transition —
 * bidirectional sync <em>and</em> the status flip — in a single call.
 *
 * <p>The pure bidirectional-sync behaviors are covered separately in
 * {@link PlayerTeamRelationshipTest}; tests here focus on the added status
 * transition introduced in issue #200.
 */
class TeamAddPlayerTest {

    @Test
    @DisplayName("addPlayer sets status to ON_TEAM for a free agent joining")
    void addPlayer_setsStatusOnTeamForFreeAgent() {
        Team team = Team.builder().id(1L).name("Raptors").build();
        Player player = Player.builder()
                .id(10L)
                .firstName("Alex").lastName("Brown")
                .status("FREE_AGENT")
                .build();

        team.addPlayer(player);

        assertThat(player.getStatus()).isEqualTo("ON_TEAM");
        assertThat(player.getTeam()).isSameAs(team);
        assertThat(team.getPlayers()).containsExactly(player);
    }

    @Test
    @DisplayName("addPlayer flips status to ON_TEAM even when moving from another team")
    void addPlayer_setsStatusWhenTransferring() {
        Team teamA = Team.builder().id(1L).name("Raptors").build();
        Team teamB = Team.builder().id(2L).name("Lakers").build();
        Player player = Player.builder()
                .id(10L)
                .firstName("Alex").lastName("Brown")
                .status("FREE_AGENT")
                .build();
        teamA.addPlayer(player);
        // Simulate stale status — caller mutated outside the helper
        player.setStatus("PENDING");

        teamB.addPlayer(player);

        assertThat(player.getStatus()).isEqualTo("ON_TEAM");
        assertThat(player.getTeam()).isSameAs(teamB);
        assertThat(teamA.getPlayers()).doesNotContain(player);
        assertThat(teamB.getPlayers()).containsExactly(player);
    }

    @Test
    @DisplayName("addPlayer(null) is a no-op and does not touch any state")
    void addPlayer_nullIsNoOp() {
        Team team = Team.builder().id(1L).name("Raptors").build();

        team.addPlayer(null);

        assertThat(team.getPlayers()).isEmpty();
    }

    @Test
    @DisplayName("addPlayer is idempotent — status stays ON_TEAM, roster unchanged")
    void addPlayer_idempotentOnRepeatedCall() {
        Team team = Team.builder().id(1L).name("Raptors").build();
        Player player = Player.builder()
                .id(10L)
                .firstName("Alex").lastName("Brown")
                .status("FREE_AGENT")
                .build();

        team.addPlayer(player);
        team.addPlayer(player);

        assertThat(player.getStatus()).isEqualTo("ON_TEAM");
        assertThat(team.getPlayers()).containsExactly(player);
    }
}
