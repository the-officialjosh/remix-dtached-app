package com.dtached.team.domain.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * Pure Java unit tests for the bidirectional Player ↔ Team relationship helpers.
 *
 * <p>Covers:
 * <ul>
 *   <li>{@link Player#assignToTeam(Team)} keeps both sides in sync</li>
 *   <li>{@link Player#removeFromTeam()} clears both sides</li>
 *   <li>Reassignment from team A to team B removes from A's roster and adds to B's</li>
 *   <li>{@link Team#addPlayer(Player)} / {@link Team#removePlayer(Player)} stay idempotent</li>
 * </ul>
 *
 * <p>These helpers close the gap flagged in issue #243 — the Lombok-generated
 * {@code setTeam} only touches the owning FK, leaving the inverse
 * {@code Team.players} collection stale inside the current persistence session.
 */
class PlayerTeamRelationshipTest {

    @Test
    @DisplayName("assignToTeam syncs both sides")
    void assignToTeamSyncsBothSides() {
        Team team = Team.builder().name("Raptors").build();
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();

        player.assignToTeam(team);

        assertThat(player.getTeam()).isSameAs(team);
        assertThat(team.getPlayers()).containsExactly(player);
    }

    @Test
    @DisplayName("assignToTeam is idempotent when the player is already on the team")
    void assignToTeamIdempotent() {
        Team team = Team.builder().name("Raptors").build();
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();

        player.assignToTeam(team);
        player.assignToTeam(team);

        assertThat(team.getPlayers()).containsExactly(player);
    }

    @Test
    @DisplayName("removeFromTeam clears both sides")
    void removeFromTeamClearsBothSides() {
        Team team = Team.builder().name("Raptors").build();
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();
        player.assignToTeam(team);

        player.removeFromTeam();

        assertThat(player.getTeam()).isNull();
        assertThat(team.getPlayers()).isEmpty();
    }

    @Test
    @DisplayName("removeFromTeam is a no-op when the player has no team")
    void removeFromTeamNoOpWhenUnassigned() {
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();

        player.removeFromTeam();

        assertThat(player.getTeam()).isNull();
    }

    @Test
    @DisplayName("reassignment removes from old team and adds to new team")
    void reassignmentMovesBetweenTeams() {
        Team teamA = Team.builder().name("Raptors").build();
        Team teamB = Team.builder().name("Lakers").build();
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();

        player.assignToTeam(teamA);
        player.assignToTeam(teamB);

        assertThat(player.getTeam()).isSameAs(teamB);
        assertThat(teamA.getPlayers()).doesNotContain(player);
        assertThat(teamB.getPlayers()).containsExactly(player);
    }

    @Test
    @DisplayName("assignToTeam(null) behaves like removeFromTeam")
    void assignToNullRemovesFromTeam() {
        Team team = Team.builder().name("Raptors").build();
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();
        player.assignToTeam(team);

        player.assignToTeam(null);

        assertThat(player.getTeam()).isNull();
        assertThat(team.getPlayers()).isEmpty();
    }

    @Test
    @DisplayName("Team.addPlayer syncs both sides")
    void teamAddPlayerSyncsBothSides() {
        Team team = Team.builder().name("Raptors").build();
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();

        team.addPlayer(player);

        assertThat(player.getTeam()).isSameAs(team);
        assertThat(team.getPlayers()).containsExactly(player);
    }

    @Test
    @DisplayName("Team.addPlayer is idempotent")
    void teamAddPlayerIdempotent() {
        Team team = Team.builder().name("Raptors").build();
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();

        team.addPlayer(player);
        team.addPlayer(player);

        assertThat(team.getPlayers()).containsExactly(player);
    }

    @Test
    @DisplayName("Team.removePlayer detaches the player")
    void teamRemovePlayerDetaches() {
        Team team = Team.builder().name("Raptors").build();
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();
        team.addPlayer(player);

        team.removePlayer(player);

        assertThat(team.getPlayers()).isEmpty();
        assertThat(player.getTeam()).isNull();
    }

    @Test
    @DisplayName("Team.addPlayer moves a player off their previous team")
    void teamAddPlayerMovesFromPreviousTeam() {
        Team teamA = Team.builder().name("Raptors").build();
        Team teamB = Team.builder().name("Lakers").build();
        Player player = Player.builder().firstName("Alex").lastName("Brown").build();
        teamA.addPlayer(player);

        teamB.addPlayer(player);

        assertThat(player.getTeam()).isSameAs(teamB);
        assertThat(teamA.getPlayers()).doesNotContain(player);
        assertThat(teamB.getPlayers()).containsExactly(player);
    }
}
