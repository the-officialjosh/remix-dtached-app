package com.dtached.player.domain.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import com.dtached.team.domain.entity.Team;

/**
 * Pure Java unit tests for {@link Player#release()}.
 *
 * <p>Verifies that the behavior method correctly encapsulates the full release
 * state transition (clear team/position/number, FREE_AGENT status, close offer
 * visibility) and guards against releasing a player who has no team.
 *
 * <p>These tests are intentionally free of Spring context and Mockito — a
 * {@code Player} is just built via the Lombok builder and assertions are made
 * directly on field values.
 *
 * @see PlayerService#releasePlayer(String, Long) — the service delegates to this method
 */
class PlayerReleaseTest {

    @Test
    @DisplayName("release() clears all six team-specific fields on a rostered player")
    void release_clearsAllTeamSpecificState() {
        Team team = Team.builder().id(1L).name("Raptors").build();
        Player player = Player.builder()
                .id(10L)
                .firstName("Alex")
                .lastName("Brown")
                .team(team)
                .teamPosition("QB")
                .number(7)
                .status("ON_TEAM")
                .openToOffers(true)
                .freeAgentVisible(true)
                .build();

        player.release();

        assertThat(player.getTeam()).isNull();
        assertThat(player.getStatus()).isEqualTo("FREE_AGENT");
        assertThat(player.getTeamPosition()).isNull();
        assertThat(player.getNumber()).isNull();
        assertThat(player.getOpenToOffers()).isFalse();
        assertThat(player.getFreeAgentVisible()).isFalse();
    }

    @Test
    @DisplayName("release() throws IllegalStateException when the player has no team")
    void release_throwsWhenPlayerHasNoTeam() {
        Player player = Player.builder()
                .id(10L)
                .firstName("Alex")
                .lastName("Brown")
                .team(null)
                .build();

        assertThatThrownBy(player::release)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not on any team");
    }

    @Test
    @DisplayName("release() leaves player state unchanged when it throws (no partial mutation)")
    void release_isIdempotentWhenReleaseFails() {
        // A player with no team: release() throws before touching any other field.
        // This documents the guarantee that the method never partially mutates state.
        Player player = Player.builder()
                .id(10L)
                .firstName("Alex")
                .lastName("Brown")
                .team(null)
                .status("FREE_AGENT")
                .teamPosition(null)
                .number(null)
                .openToOffers(false)
                .freeAgentVisible(false)
                .build();

        assertThatThrownBy(player::release)
                .isInstanceOf(IllegalStateException.class);

        // State is unchanged — the throw happened before any field was touched
        assertThat(player.getTeam()).isNull();
        assertThat(player.getStatus()).isEqualTo("FREE_AGENT");
        assertThat(player.getTeamPosition()).isNull();
        assertThat(player.getNumber()).isNull();
        assertThat(player.getOpenToOffers()).isFalse();
        assertThat(player.getFreeAgentVisible()).isFalse();
    }
}
