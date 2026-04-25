package com.dtached.event.recap.application.service;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecapDraftGeneratorTest {

    @Mock private GameRepository gameRepository;
    @InjectMocks private RecapDraftGenerator generator;

    private TournamentEvent event(Long id, String name) {
        TournamentEvent e = TournamentEvent.builder()
                .name(name)
                .startDate(LocalDate.of(2026, 5, 1))
                .endDate(LocalDate.of(2026, 5, 2))
                .format("7v7")
                .build();
        e.setId(id);
        return e;
    }

    private Game game(String home, int hs, String away, int as, String status, int hour) {
        Team h = Team.builder().name(home).build();
        Team a = Team.builder().name(away).build();
        return Game.builder()
                .homeTeam(h).awayTeam(a)
                .homeScore(hs).awayScore(as)
                .status(status)
                .startTime(LocalDateTime.of(2026, 5, 1, hour, 0))
                .build();
    }

    @Test
    void generate_withNoFinalGames_returnsPlaceholder() {
        TournamentEvent e = event(1L, "Spring Classic");
        when(gameRepository.findByEventId(1L)).thenReturn(List.of());

        String md = generator.generate(e);
        assertThat(md).contains("Spring Classic");
        assertThat(md).contains("No final results");
    }

    @Test
    void generate_includesFinalScoresWithWinner() {
        TournamentEvent e = event(2L, "May Cup");
        when(gameRepository.findByEventId(2L)).thenReturn(List.of(
                game("Eagles", 21, "Bears", 14, "FINAL", 10),
                game("Wolves", 7, "Hawks", 7, "final", 12)
        ));

        String md = generator.generate(e);
        assertThat(md).contains("**Eagles** 21 — 14 **Bears**");
        assertThat(md).contains("Winner: Eagles");
        assertThat(md).contains("Winner: Tie");
    }

    @Test
    void generate_skipsNonFinalGames() {
        TournamentEvent e = event(3L, "June Jam");
        when(gameRepository.findByEventId(3L)).thenReturn(List.of(
                game("A", 0, "B", 0, "scheduled", 10),
                game("C", 14, "D", 7, "FINAL", 11)
        ));

        String md = generator.generate(e);
        assertThat(md).contains("**C** 14 — 7 **D**");
        assertThat(md).doesNotContain("**A** 0 — 0 **B**");
    }
}
