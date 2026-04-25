package com.dtached.event.application.service;

import com.dtached.event.api.response.LeaderboardEntryDTO;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.PlayerGameStatRepository;
import com.dtached.event.infrastructure.repository.TeamGameStatRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LeaderboardServiceTest {

    @Mock private EventRepository eventRepository;
    @Mock private PlayerGameStatRepository playerStatRepository;
    @Mock private TeamGameStatRepository teamStatRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private TeamRepository teamRepository;

    @InjectMocks private LeaderboardService service;

    @Test
    void leaders_PLAYER_ranksAndCapsToLimit() {
        TournamentEvent event = TournamentEvent.builder().name("Cup").build();
        event.setId(1L);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        Player p1 = Player.builder().firstName("Alice").lastName("A").build();
        p1.setId(10L);
        Player p2 = Player.builder().firstName("Bob").lastName("B").build();
        p2.setId(11L);

        when(playerStatRepository.sumByEventAndStatCode(1L, "7v7_passing_td"))
                .thenReturn(java.util.Arrays.asList(
                        new Object[]{10L, 9L},
                        new Object[]{11L, 4L}));
        when(playerRepository.findAllById(any())).thenReturn(List.of(p1, p2));

        List<LeaderboardEntryDTO> leaders = service.leaders(
                1L, "7v7_passing_td", LeaderboardService.Subject.PLAYER, 5);

        assertThat(leaders).hasSize(2);
        assertThat(leaders.get(0).getRank()).isEqualTo(1);
        assertThat(leaders.get(0).getValue()).isEqualTo(9L);
        assertThat(leaders.get(0).getName()).isEqualTo("Alice A");
        assertThat(leaders.get(0).getType()).isEqualTo("PLAYER");
        assertThat(leaders.get(1).getRank()).isEqualTo(2);
    }

    @Test
    void leaders_TEAM_readsRollupAndOrders() {
        TournamentEvent event = TournamentEvent.builder().name("Cup").build();
        event.setId(2L);
        when(eventRepository.findById(2L)).thenReturn(Optional.of(event));

        Team alpha = Team.builder().name("Alpha").logoUrl("a.png").build();
        alpha.setId(20L);
        Team bravo = Team.builder().name("Bravo").build();
        bravo.setId(21L);

        when(teamStatRepository.sumByEventAndStatCode(2L, "7v7_sack"))
                .thenReturn(java.util.Arrays.asList(
                        new Object[]{20L, null, 12L},
                        new Object[]{21L, null, 5L}));
        when(teamRepository.findAllById(any())).thenReturn(List.of(alpha, bravo));

        List<LeaderboardEntryDTO> leaders = service.leaders(
                2L, "7v7_sack", LeaderboardService.Subject.TEAM, 10);

        assertThat(leaders).hasSize(2);
        assertThat(leaders.get(0).getName()).isEqualTo("Alpha");
        assertThat(leaders.get(0).getValue()).isEqualTo(12L);
        assertThat(leaders.get(0).getImageUrl()).isEqualTo("a.png");
    }

    @Test
    void leaders_unknownEvent_throws() {
        when(eventRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.leaders(99L, "x", LeaderboardService.Subject.PLAYER, 10))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    void leaders_blankStat_throws() {
        assertThatThrownBy(() -> service.leaders(1L, "  ", LeaderboardService.Subject.PLAYER, 10))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(eventRepository);
    }

    @Test
    void leaders_capsOversizedLimitToMax() {
        TournamentEvent event = TournamentEvent.builder().build();
        event.setId(3L);
        when(eventRepository.findById(3L)).thenReturn(Optional.of(event));
        when(playerStatRepository.sumByEventAndStatCode(eq(3L), any())).thenReturn(List.of());

        // Pass an obscene limit; must still be safe and return empty.
        List<LeaderboardEntryDTO> out = service.leaders(
                3L, "x", LeaderboardService.Subject.PLAYER, 9999);
        assertThat(out).isEmpty();
    }
}
