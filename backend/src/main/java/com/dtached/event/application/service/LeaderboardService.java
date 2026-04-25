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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Public-facing leaderboard service backing
 * {@code GET /api/public/events/{id}/leaders?stat=&type=&limit=} (E.4 / #758).
 *
 * <p>{@code type=PLAYER} aggregates {@link com.dtached.event.domain.entity.PlayerGameStat}
 * across every game in the event, grouped by player. {@code type=TEAM} reads
 * the persisted {@link com.dtached.event.domain.entity.TeamGameStat} rollup
 * (E.3) and folds across games per team — no live aggregation, no JVM-side
 * grouping for team queries.
 *
 * <p>References issue #758 — Tournament v2 E.4.
 */
@Service
@RequiredArgsConstructor
public class LeaderboardService {

    public static final int DEFAULT_LIMIT = 10;
    public static final int MAX_LIMIT = 50;

    private final EventRepository eventRepository;
    private final PlayerGameStatRepository playerStatRepository;
    private final TeamGameStatRepository teamStatRepository;
    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;

    public enum Subject {
        PLAYER, TEAM
    }

    @Transactional(readOnly = true)
    public List<LeaderboardEntryDTO> leaders(Long eventId, String statCode, Subject type, int limit) {
        if (statCode == null || statCode.isBlank()) {
            throw new IllegalArgumentException("statCode is required");
        }
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EntityNotFoundException("Event " + eventId + " not found"));
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? DEFAULT_LIMIT : limit, MAX_LIMIT));

        return type == Subject.TEAM
                ? teamLeaders(event.getId(), statCode, safeLimit)
                : playerLeaders(event.getId(), statCode, safeLimit);
    }

    private List<LeaderboardEntryDTO> playerLeaders(Long eventId, String statCode, int limit) {
        List<Object[]> rows = playerStatRepository.sumByEventAndStatCode(eventId, statCode);
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Long> playerIds = rows.stream().map(r -> (Long) r[0]).limit(limit).toList();
        Map<Long, Player> players = playerRepository.findAllById(playerIds).stream()
                .collect(Collectors.toMap(Player::getId, p -> p));

        List<LeaderboardEntryDTO> out = new java.util.ArrayList<>(playerIds.size());
        int rank = 0;
        for (Object[] row : rows) {
            if (out.size() >= limit) break;
            Long playerId = (Long) row[0];
            long total = ((Number) row[1]).longValue();
            Player player = players.get(playerId);
            if (player == null) continue;
            rank++;
            out.add(LeaderboardEntryDTO.builder()
                    .rank(rank)
                    .type(Subject.PLAYER.name())
                    .subjectId(playerId)
                    .name(displayName(player))
                    .value(total)
                    .imageUrl(player.getPhotoUrl())
                    .build());
        }
        return out;
    }

    private List<LeaderboardEntryDTO> teamLeaders(Long eventId, String statCode, int limit) {
        List<Object[]> rows = teamStatRepository.sumByEventAndStatCode(eventId, statCode);
        if (rows.isEmpty()) {
            return List.of();
        }
        List<Long> teamIds = rows.stream().map(r -> (Long) r[0]).limit(limit).toList();
        Map<Long, Team> teams = teamRepository.findAllById(teamIds).stream()
                .collect(Collectors.toMap(Team::getId, t -> t));

        List<LeaderboardEntryDTO> out = new java.util.ArrayList<>(teamIds.size());
        int rank = 0;
        for (Object[] row : rows) {
            if (out.size() >= limit) break;
            Long teamId = (Long) row[0];
            long total = ((Number) row[2]).longValue();
            Team team = teams.get(teamId);
            if (team == null) continue;
            rank++;
            out.add(LeaderboardEntryDTO.builder()
                    .rank(rank)
                    .type(Subject.TEAM.name())
                    .subjectId(teamId)
                    .name(team.getName())
                    .value(total)
                    .imageUrl(team.getLogoUrl())
                    .build());
        }
        return out;
    }

    private static String displayName(Player p) {
        String first = p.getFirstName() == null ? "" : p.getFirstName();
        String last = p.getLastName() == null ? "" : p.getLastName();
        String joined = (first + " " + last).trim();
        return joined.isEmpty() ? ("#" + p.getId()) : joined;
    }
}
