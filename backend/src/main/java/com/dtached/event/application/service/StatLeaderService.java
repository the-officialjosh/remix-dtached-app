package com.dtached.event.application.service;

import com.dtached.event.api.response.StatLeaderEntryDTO;
import com.dtached.event.api.response.StatLeadersDTO;
import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.PlayerGameStatRepository;
import com.dtached.event.infrastructure.repository.StatDefinitionRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Computes per-stat leaderboards for a published event. One entry per
 * stat_definition referenced by any recorded play in the event, each with the
 * top {@value #TOP_N} players ranked by summed value.
 *
 * <p>Backs the public stat-leaders module (E.8) rendered on event pages
 * (D.1). Pulls raw aggregates from {@code player_game_stat} via
 * {@link PlayerGameStatRepository#sumByEvent(Long)} so the query stays a
 * single GROUP BY rather than N per-stat queries.
 *
 * <p>References issue #781 — Tournament v2 E.8.
 */
@Service
@RequiredArgsConstructor
public class StatLeaderService {

    static final int TOP_N = 5;

    private final PlayerGameStatRepository statRepository;
    private final StatDefinitionRepository statDefinitionRepository;
    private final PlayerRepository playerRepository;
    private final EventRepository eventRepository;

    @Transactional(readOnly = true)
    public List<StatLeadersDTO> leadersByEventId(Long eventId) {
        eventRepository.findById(eventId)
                .orElseThrow(() -> new EntityNotFoundException("Event " + eventId + " not found"));
        return compute(eventId);
    }

    @Transactional(readOnly = true)
    public List<StatLeadersDTO> leadersByEventSlug(String slug) {
        TournamentEvent event = eventRepository.findBySlug(slug)
                .orElseThrow(() -> new EntityNotFoundException("Event " + slug + " not found"));
        return compute(event.getId());
    }

    private List<StatLeadersDTO> compute(Long eventId) {
        List<Object[]> rows = statRepository.sumByEvent(eventId);
        if (rows.isEmpty()) {
            return List.of();
        }

        // Gather distinct player and stat-definition ids for batch fetch
        Set<Long> playerIds = new HashSet<>();
        Set<Long> statDefIds = new HashSet<>();
        for (Object[] r : rows) {
            playerIds.add((Long) r[0]);
            statDefIds.add((Long) r[1]);
        }

        Map<Long, Player> players = playerRepository.findAllById(playerIds).stream()
                .collect(Collectors.toMap(Player::getId, p -> p));
        Map<Long, StatDefinition> defs = statDefinitionRepository.findAllById(statDefIds).stream()
                .collect(Collectors.toMap(StatDefinition::getId, d -> d));

        // Group entries by stat definition
        Map<Long, List<StatLeaderEntryDTO>> byDef = new LinkedHashMap<>();
        for (Object[] r : rows) {
            Long playerId = (Long) r[0];
            Long defId = (Long) r[1];
            long total = ((Number) r[2]).longValue();
            Player player = players.get(playerId);
            if (player == null) continue;
            byDef.computeIfAbsent(defId, k -> new ArrayList<>()).add(StatLeaderEntryDTO.builder()
                    .playerId(playerId)
                    .playerName(player.getFirstName() + " " + player.getLastName())
                    .playerSlug(player.getScoutingSlug())
                    .photoUrl(player.getPhotoUrl())
                    .teamId(player.getTeam() == null ? null : player.getTeam().getId())
                    .teamName(player.getTeam() == null ? null : player.getTeam().getName())
                    .total(total)
                    .build());
        }

        List<StatLeadersDTO> result = new ArrayList<>();
        for (Map.Entry<Long, List<StatLeaderEntryDTO>> entry : byDef.entrySet()) {
            StatDefinition def = defs.get(entry.getKey());
            if (def == null) continue;
            List<StatLeaderEntryDTO> leaders = entry.getValue().stream()
                    .sorted(Comparator.comparingLong(StatLeaderEntryDTO::getTotal).reversed())
                    .limit(TOP_N)
                    .toList();
            for (int i = 0; i < leaders.size(); i++) {
                leaders.get(i).setRank(i + 1);
            }
            result.add(StatLeadersDTO.builder()
                    .statDefinitionId(def.getId())
                    .statCode(def.getCode())
                    .statLabel(def.getLabel())
                    .side(def.getSide() == null ? null : def.getSide().name())
                    .sportFormat(def.getSportFormat() == null ? null : def.getSportFormat().name())
                    .leaders(leaders)
                    .build());
        }
        // Stable ordering: by stat definition id
        result.sort(Comparator.comparing(StatLeadersDTO::getStatDefinitionId));
        return result;
    }
}
