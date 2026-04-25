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
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Wholesale recompute of {@code team_game_stat} rows for a given game.
 *
 * <p>Strategy is delete-and-insert: {@link #recalculate(Long)} drops every
 * existing rollup row for the game, then re-derives them from the live
 * {@code player_game_stat} rows (filtered through the soft-delete restriction)
 * grouped by (team, stat_definition). The aggregate column is chosen per
 * {@link StatDefinition#getAggregateType()}: SUM, MAX, or COUNT.
 *
 * <p>Runs {@code Propagation.REQUIRED} so a caller's transaction (typically
 * {@code PlayerStatService.record/softDelete/update}) wraps both the player
 * mutation and the rollup — readers never see a torn state.
 *
 * <p>References issue #752 — Tournament v2 E.3.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TeamStatAggregationService {

    private final TeamGameStatRepository teamStatRepository;
    private final PlayerGameStatRepository playerStatRepository;
    private final GameRepository gameRepository;
    private final TeamRepository teamRepository;
    private final StatDefinitionRepository statDefinitionRepository;

    @Transactional(propagation = Propagation.REQUIRED)
    public void recalculate(Long gameId) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new EntityNotFoundException("Game " + gameId + " not found"));

        teamStatRepository.deleteByGameId(gameId);

        List<Object[]> groups = playerStatRepository.aggregateByGameForRollup(gameId);
        if (groups.isEmpty()) {
            return;
        }

        // Batch hydrate referenced teams + stat defs to avoid N+1.
        List<Long> teamIds = groups.stream().map(r -> (Long) r[0]).distinct().toList();
        List<Long> defIds = groups.stream().map(r -> (Long) r[1]).distinct().toList();

        Map<Long, Team> teamsById = teamRepository.findAllById(teamIds).stream()
                .collect(Collectors.toMap(Team::getId, t -> t));
        Map<Long, StatDefinition> defsById = statDefinitionRepository.findAllById(defIds).stream()
                .collect(Collectors.toMap(StatDefinition::getId, d -> d));

        List<TeamGameStat> toInsert = new ArrayList<>(groups.size());
        for (Object[] row : groups) {
            Long teamId = (Long) row[0];
            Long defId = (Long) row[1];
            long sum = ((Number) row[2]).longValue();
            long max = ((Number) row[3]).longValue();
            long count = ((Number) row[4]).longValue();

            Team team = teamsById.get(teamId);
            StatDefinition def = defsById.get(defId);
            if (team == null || def == null) {
                log.warn("Skipping rollup row for game {} — team {} or stat def {} missing",
                        gameId, teamId, defId);
                continue;
            }

            long value = switch (def.getAggregateType() == null
                    ? StatAggregateType.SUM : def.getAggregateType()) {
                case SUM -> sum;
                case MAX -> max;
                case COUNT -> count;
            };

            toInsert.add(TeamGameStat.builder()
                    .game(game)
                    .team(team)
                    .statDefinition(def)
                    .value(value)
                    .build());
        }
        teamStatRepository.saveAll(toInsert);
    }
}
