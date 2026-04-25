package com.dtached.event.application.service;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.domain.entity.TeamGameStat;
import com.dtached.event.domain.enums.StatAggregateType;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.PlayerGameStatRepository;
import com.dtached.event.infrastructure.repository.StatDefinitionRepository;
import com.dtached.event.infrastructure.repository.TeamGameStatRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeamStatAggregationServiceTest {

    @Mock private TeamGameStatRepository teamStatRepository;
    @Mock private PlayerGameStatRepository playerStatRepository;
    @Mock private GameRepository gameRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private StatDefinitionRepository statDefinitionRepository;

    @InjectMocks private TeamStatAggregationService service;

    @Test
    void recalculate_chooses_SUM_column_for_SUM_definitions() {
        Long gameId = 100L;
        Game game = Game.builder().build();
        game.setId(gameId);
        Team team = Team.builder().name("A").build();
        team.setId(7L);
        StatDefinition def = StatDefinition.builder()
                .code("7v7_passing_td").label("PTD")
                .aggregateType(StatAggregateType.SUM).build();
        def.setId(3L);

        when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
        // (teamId, defId, sum=10, max=5, count=3)
        when(playerStatRepository.aggregateByGameForRollup(gameId))
                .thenReturn(java.util.Collections.singletonList(new Object[]{7L, 3L, 10L, 5L, 3L}));
        when(teamRepository.findAllById(any())).thenReturn(List.of(team));
        when(statDefinitionRepository.findAllById(any())).thenReturn(List.of(def));

        service.recalculate(gameId);

        verify(teamStatRepository).deleteByGameId(gameId);
        ArgumentCaptor<List<TeamGameStat>> cap = ArgumentCaptor.forClass(List.class);
        verify(teamStatRepository).saveAll(cap.capture());
        assertThat(cap.getValue()).singleElement()
                .satisfies(t -> assertThat(t.getValue()).isEqualTo(10L));
    }

    @Test
    void recalculate_chooses_MAX_column_for_MAX_definitions() {
        Long gameId = 200L;
        Game game = Game.builder().build();
        game.setId(gameId);
        Team team = Team.builder().name("A").build();
        team.setId(7L);
        StatDefinition def = StatDefinition.builder()
                .code("7v7_long_td").label("LongTD")
                .aggregateType(StatAggregateType.MAX).build();
        def.setId(4L);

        when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
        when(playerStatRepository.aggregateByGameForRollup(gameId))
                .thenReturn(java.util.Collections.singletonList(new Object[]{7L, 4L, 10L, 5L, 3L}));
        when(teamRepository.findAllById(any())).thenReturn(List.of(team));
        when(statDefinitionRepository.findAllById(any())).thenReturn(List.of(def));

        service.recalculate(gameId);

        ArgumentCaptor<List<TeamGameStat>> cap = ArgumentCaptor.forClass(List.class);
        verify(teamStatRepository).saveAll(cap.capture());
        assertThat(cap.getValue()).singleElement()
                .satisfies(t -> assertThat(t.getValue()).isEqualTo(5L));
    }

    @Test
    void recalculate_chooses_COUNT_column_for_COUNT_definitions() {
        Long gameId = 300L;
        Game game = Game.builder().build();
        game.setId(gameId);
        Team team = Team.builder().name("A").build();
        team.setId(7L);
        StatDefinition def = StatDefinition.builder()
                .code("7v7_play_count").label("Plays")
                .aggregateType(StatAggregateType.COUNT).build();
        def.setId(5L);

        when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
        when(playerStatRepository.aggregateByGameForRollup(gameId))
                .thenReturn(java.util.Collections.singletonList(new Object[]{7L, 5L, 10L, 5L, 3L}));
        when(teamRepository.findAllById(any())).thenReturn(List.of(team));
        when(statDefinitionRepository.findAllById(any())).thenReturn(List.of(def));

        service.recalculate(gameId);

        ArgumentCaptor<List<TeamGameStat>> cap = ArgumentCaptor.forClass(List.class);
        verify(teamStatRepository).saveAll(cap.capture());
        assertThat(cap.getValue()).singleElement()
                .satisfies(t -> assertThat(t.getValue()).isEqualTo(3L));
    }

    @Test
    void recalculate_emptyGame_deletesAndSkipsInsert() {
        Long gameId = 400L;
        Game game = Game.builder().build();
        game.setId(gameId);
        when(gameRepository.findById(gameId)).thenReturn(Optional.of(game));
        when(playerStatRepository.aggregateByGameForRollup(gameId)).thenReturn(List.of());

        service.recalculate(gameId);

        verify(teamStatRepository).deleteByGameId(gameId);
        verify(teamStatRepository, never()).saveAll(any());
    }
}
