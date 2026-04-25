package com.dtached.event.application.service;

import com.dtached.event.api.response.AwardDTO;
import com.dtached.event.api.response.LeaderboardEntryDTO;
import com.dtached.event.api.response.TopPerformerDTO;
import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.StatSportFormat;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.StatDefinitionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link TopPerformerService} (E.12 / #862).
 */
@ExtendWith(MockitoExtension.class)
class TopPerformerServiceTest {

    @Mock private EventRepository eventRepository;
    @Mock private StatDefinitionRepository statDefinitionRepository;
    @Mock private LeaderboardService leaderboardService;
    @Mock private AwardService awardService;

    @InjectMocks private TopPerformerService service;

    @Test
    void topPerformers_unionsLeadersAndAwards_andRanksByScore() {
        TournamentEvent event = TournamentEvent.builder().name("Spring Cup").format("7v7").build();
        event.setId(1L);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));

        StatDefinition td = StatDefinition.builder().code("7v7_passing_td").label("Passing TDs")
                .sportFormat(StatSportFormat.SEVEN_V_SEVEN).build();
        td.setId(10L);
        when(statDefinitionRepository.findBySportFormat(StatSportFormat.SEVEN_V_SEVEN))
                .thenReturn(List.of(td));

        // Alice rank 1 (4 pts), Bob rank 2 (3 pts), Carol rank 3 (2 pts).
        when(leaderboardService.leaders(eq(1L), eq("7v7_passing_td"),
                eq(LeaderboardService.Subject.PLAYER), eq(TopPerformerService.LEADERS_PER_STAT)))
                .thenReturn(List.of(
                        LeaderboardEntryDTO.builder().rank(1).type("PLAYER")
                                .subjectId(100L).name("Alice").value(10L).build(),
                        LeaderboardEntryDTO.builder().rank(2).type("PLAYER")
                                .subjectId(101L).name("Bob").value(7L).build(),
                        LeaderboardEntryDTO.builder().rank(3).type("PLAYER")
                                .subjectId(102L).name("Carol").value(5L).build()));

        // Bob also wins EVENT_MVP (5 pts) so totals: Alice 4, Bob 8, Carol 2.
        when(awardService.listByEvent(1L)).thenReturn(List.of(
                AwardDTO.builder().playerId(101L).playerName("Bob").teamId(99L).teamName("Bandits")
                        .awardType("EVENT_MVP").awardTypeLabel("Event MVP").build()));

        List<TopPerformerDTO> result = service.topPerformers(1L, 10);

        assertThat(result).hasSize(3);
        assertThat(result.get(0).getPlayerName()).isEqualTo("Bob");
        assertThat(result.get(0).getScore()).isEqualTo(8);
        assertThat(result.get(0).getRecognitions()).hasSize(2);
        assertThat(result.get(0).getTeamName()).isEqualTo("Bandits");

        assertThat(result.get(1).getPlayerName()).isEqualTo("Alice");
        assertThat(result.get(1).getScore()).isEqualTo(4);

        assertThat(result.get(2).getPlayerName()).isEqualTo("Carol");
        assertThat(result.get(2).getScore()).isEqualTo(2);
    }

    @Test
    void topPerformers_clampLimit_betweenOneAndMax() {
        TournamentEvent event = TournamentEvent.builder().name("E").format("7v7").build();
        event.setId(1L);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(statDefinitionRepository.findBySportFormat(StatSportFormat.SEVEN_V_SEVEN))
                .thenReturn(List.of());
        when(awardService.listByEvent(1L)).thenReturn(List.of());

        assertThat(service.topPerformers(1L, 0)).isEmpty(); // 0 -> default 20, but no data
        assertThat(service.topPerformers(1L, 999)).isEmpty(); // clamped to MAX
    }

    @Test
    void topPerformers_skipsAwardsWithoutPlayer() {
        TournamentEvent event = TournamentEvent.builder().name("E").format("7v7").build();
        event.setId(1L);
        when(eventRepository.findById(1L)).thenReturn(Optional.of(event));
        when(statDefinitionRepository.findBySportFormat(StatSportFormat.SEVEN_V_SEVEN))
                .thenReturn(List.of());
        when(awardService.listByEvent(1L)).thenReturn(List.of(
                AwardDTO.builder().playerId(null).awardType("EVENT_MVP").build()));

        assertThat(service.topPerformers(1L, 10)).isEmpty();
    }
}
