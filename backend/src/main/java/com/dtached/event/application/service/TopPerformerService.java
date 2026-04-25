package com.dtached.event.application.service;

import com.dtached.event.api.response.AwardDTO;
import com.dtached.event.api.response.LeaderboardEntryDTO;
import com.dtached.event.api.response.TopPerformerDTO;
import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.StatSportFormat;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.StatDefinitionRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Aggregates statistical leaderboard winners (top-N per stat) and manually
 * granted awards into a unified per-player ranking surfaced at
 * {@code GET /api/public/events/{eventId}/top-performers?limit=N}.
 *
 * <p>Score weighting: an AWARD adds 5 points, a STAT_LEADER appearance adds
 * {@code max(1, 4 - rankIndex)} (rank 1 = 4 points, rank 2 = 3, rank 3 = 2,
 * rank 4+ = 1). Two players sharing the same award type or stat code is
 * possible — both accrue points.
 *
 * <p>References issue #862 — Tournament v2 E.12.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TopPerformerService {

    public static final int DEFAULT_LIMIT = 20;
    public static final int MAX_LIMIT = 50;
    public static final int LEADERS_PER_STAT = 3;
    private static final int AWARD_WEIGHT = 5;

    private final EventRepository eventRepository;
    private final StatDefinitionRepository statDefinitionRepository;
    private final LeaderboardService leaderboardService;
    private final AwardService awardService;

    @Transactional(readOnly = true)
    public List<TopPerformerDTO> topPerformers(Long eventId, int limit) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EntityNotFoundException("Event " + eventId + " not found"));
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? DEFAULT_LIMIT : limit, MAX_LIMIT));

        Map<Long, Aggregate> byPlayer = new LinkedHashMap<>();

        // 1) Stat leaderboards — pull top-N per stat definition matching the event's sport format.
        StatSportFormat format = AwardService.parseEventFormat(event.getFormat());
        List<StatDefinition> defs = (format == null)
                ? statDefinitionRepository.findAll()
                : statDefinitionRepository.findBySportFormat(format);

        for (StatDefinition def : defs) {
            List<LeaderboardEntryDTO> leaders;
            try {
                leaders = leaderboardService.leaders(
                        eventId, def.getCode(), LeaderboardService.Subject.PLAYER, LEADERS_PER_STAT);
            } catch (RuntimeException ex) {
                log.warn("top-performers: skip stat {} for event {}: {}",
                        def.getCode(), eventId, ex.getMessage());
                continue;
            }
            for (int i = 0; i < leaders.size(); i++) {
                LeaderboardEntryDTO entry = leaders.get(i);
                int weight = Math.max(1, 4 - i);
                Aggregate agg = byPlayer.computeIfAbsent(entry.getSubjectId(),
                        id -> new Aggregate(id, entry.getName(), null, null, entry.getImageUrl()));
                agg.score += weight;
                agg.recognitions.add(TopPerformerDTO.Recognition.builder()
                        .kind("STAT_LEADER")
                        .code(def.getCode())
                        .label(def.getLabel())
                        .rank(entry.getRank())
                        .value(entry.getValue())
                        .build());
            }
        }

        // 2) Awards
        List<AwardDTO> awards = awardService.listByEvent(eventId);
        for (AwardDTO award : awards) {
            if (award.getPlayerId() == null) continue;
            Aggregate agg = byPlayer.computeIfAbsent(award.getPlayerId(),
                    id -> new Aggregate(id, award.getPlayerName(),
                            award.getTeamId(), award.getTeamName(), null));
            if (agg.teamId == null && award.getTeamId() != null) {
                agg.teamId = award.getTeamId();
                agg.teamName = award.getTeamName();
            }
            agg.score += AWARD_WEIGHT;
            agg.recognitions.add(TopPerformerDTO.Recognition.builder()
                    .kind("AWARD")
                    .code(award.getAwardType())
                    .label(award.getAwardTypeLabel())
                    .build());
        }

        return byPlayer.values().stream()
                .sorted(Comparator.comparingInt((Aggregate a) -> a.score).reversed()
                        .thenComparing(a -> a.playerName == null ? "" : a.playerName))
                .limit(safeLimit)
                .map(Aggregate::toDTO)
                .toList();
    }

    private static final class Aggregate {
        final Long playerId;
        final String playerName;
        Long teamId;
        String teamName;
        final String imageUrl;
        int score;
        final List<TopPerformerDTO.Recognition> recognitions = new ArrayList<>();

        Aggregate(Long playerId, String playerName, Long teamId, String teamName, String imageUrl) {
            this.playerId = playerId;
            this.playerName = playerName;
            this.teamId = teamId;
            this.teamName = teamName;
            this.imageUrl = imageUrl;
        }

        TopPerformerDTO toDTO() {
            return TopPerformerDTO.builder()
                    .playerId(playerId)
                    .playerName(playerName)
                    .teamId(teamId)
                    .teamName(teamName)
                    .imageUrl(imageUrl)
                    .score(score)
                    .recognitions(recognitions)
                    .build();
        }
    }
}
