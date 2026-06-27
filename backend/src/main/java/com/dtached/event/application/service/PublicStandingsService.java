package com.dtached.event.application.service;

import com.dtached.event.api.response.DivisionStandingsDTO;
import com.dtached.event.api.response.PublicStandingsResponseDTO;
import com.dtached.event.api.response.StandingsRowDTO;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.mapper.StandingsMapper;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import com.dtached.team.domain.entity.Team;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-only public standings projection built from the DB-backed
 * {@link StandingsEntry} table.
 *
 * <p>Ranking uses standard competition ranking (1,2,2,4) and is computed
 * server-side per division by {@code tournamentPoints DESC,
 * pointsDifferential DESC, winPct DESC, teamName ASC}. When no event id is
 * supplied the service falls back to the most recent published event;
 * {@code 404 no_published_event} when none exist.
 *
 * <p>Issue #748 — Tournament v2 B.5.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PublicStandingsService {

    private final StandingsEntryRepository standingsEntryRepository;
    private final EventRepository eventRepository;
    private final GameRepository gameRepository;
    private final StandingsMapper standingsMapper;

    @Transactional(readOnly = true)
    public PublicStandingsResponseDTO getStandings(Long eventId) {
        TournamentEvent event = resolveEvent(eventId);
        List<StandingsEntry> entries = standingsEntryRepository.findByEventId(event.getId());

        // Merge computed standings (from completed games) with 0-0 placeholders for
        // every team that has a game in the event but hasn't played yet — so the
        // standings list all teams in each division before kickoff (#970).
        Map<DivisionKey, Map<Long, StandingsRowDTO>> byDivision = new LinkedHashMap<>();
        for (StandingsEntry e : entries) {
            StandingsRowDTO row = standingsMapper.toRowDTO(e);
            byDivision.computeIfAbsent(divisionKey(e.getDivision()), k -> new LinkedHashMap<>())
                    .putIfAbsent(row.getTeamId(), row);
        }
        for (Game g : gameRepository.findByEventId(event.getId())) {
            Map<Long, StandingsRowDTO> rows =
                    byDivision.computeIfAbsent(divisionKey(g.getDivision()), k -> new LinkedHashMap<>());
            addPlaceholderIfAbsent(rows, g.getHomeTeam());
            addPlaceholderIfAbsent(rows, g.getAwayTeam());
        }

        // Emit named divisions first (alphabetical), the null "no-division" bucket last.
        List<DivisionStandingsDTO> divisions = byDivision.entrySet().stream()
                .sorted(Comparator.comparing(
                        en -> en.getKey().name() == null ? "￿" : en.getKey().name(),
                        Comparator.naturalOrder()))
                .map(en -> buildDivision(en.getKey(), new ArrayList<>(en.getValue().values())))
                .toList();

        String updatedAt = entries.stream()
                .map(StandingsEntry::getUpdatedAt)
                .filter(dt -> dt != null)
                .max(Comparator.naturalOrder())
                .map(LocalDateTime::toString)
                .orElse(null);

        return PublicStandingsResponseDTO.builder()
                .eventId(event.getId())
                .eventName(event.getName())
                .updatedAt(updatedAt)
                .divisions(divisions)
                .build();
    }

    // ─── internals ─────────────────────────────────────────────────

    /**
     * Resolves the target event for a standings lookup. When {@code eventId}
     * is {@code null}, falls back to the most recent published event.
     *
     * <p>Fallback uses most-recent {@code startDate} among published events
     * rather than {@code updatedAt} because {@link TournamentEvent} has no
     * {@code updatedAt} column. A future migration could add one (or use
     * {@code MAX(standings_entry.updated_at)} per event); accepted as a v1
     * tradeoff for #748.
     */
    private TournamentEvent resolveEvent(Long eventId) {
        if (eventId != null) {
            return eventRepository.findById(eventId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no_published_event"));
        }
        List<TournamentEvent> published = eventRepository.findByStatusOrderByStartDateDesc("PUBLISHED");
        if (published.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "no_published_event");
        }
        // Prefer the most-recently-started published event that actually has games.
        // Standings are meaningless for the 1on1 competition events (no Game rows),
        // so skip them and land on the real team tournament (#970).
        return published.stream()
                .filter(e -> gameRepository.existsByEventId(e.getId()))
                .findFirst()
                .orElse(published.get(0));
    }

    private DivisionKey divisionKey(EventDivision d) {
        return d == null ? new DivisionKey(null, null) : new DivisionKey(d.getId(), d.getName());
    }

    /** Seed a 0-0 row for a team that has a game in the event but no entry yet (#970). */
    private void addPlaceholderIfAbsent(Map<Long, StandingsRowDTO> rows, Team team) {
        if (team == null || team.getId() == null) return;
        rows.putIfAbsent(team.getId(), StandingsRowDTO.builder()
                .teamId(team.getId())
                .teamName(team.getName())
                .wins(0).losses(0).ties(0).gamesPlayed(0)
                .pointsFor(0).pointsAgainst(0).pointsDifferential(0)
                .tournamentPoints(0)
                .winPct(BigDecimal.ZERO)
                .build());
    }

    private DivisionStandingsDTO buildDivision(DivisionKey key, List<StandingsRowDTO> rowsIn) {
        List<StandingsRowDTO> rows = rowsIn.stream()
                .sorted(rowComparator())
                .toList();

        // Standard competition ranking (1,2,2,4) for ties on (pts, pd, winPct)
        List<StandingsRowDTO> ranked = new ArrayList<>(rows.size());
        StandingsRowDTO prev = null;
        int emitted = 0;
        for (StandingsRowDTO row : rows) {
            emitted++;
            int rank = (prev != null && rowsTieForRank(prev, row)) ? prev.getRank() : emitted;
            row.setRank(rank);
            ranked.add(row);
            prev = row;
        }

        return DivisionStandingsDTO.builder()
                .divisionId(key.id())
                .divisionName(key.name())
                .entries(ranked)
                .build();
    }

    private static Comparator<StandingsRowDTO> rowComparator() {
        return Comparator
                .comparingInt((StandingsRowDTO r) -> nullSafe(r.getTournamentPoints())).reversed()
                .thenComparing(Comparator.comparingInt((StandingsRowDTO r) -> nullSafe(r.getPointsDifferential())).reversed())
                .thenComparing(Comparator.comparing(
                        StandingsRowDTO::getWinPct,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .thenComparing(Comparator.comparing(
                        StandingsRowDTO::getTeamName,
                        Comparator.nullsLast(Comparator.naturalOrder())));
    }

    private static int nullSafe(Integer v) { return v == null ? 0 : v; }

    private static boolean rowsTieForRank(StandingsRowDTO a, StandingsRowDTO b) {
        // Tie on the competitive tuple (pts, pd, winPct). teamName is only the
        // final comparator tiebreaker for deterministic ordering — not a
        // competitive dimension — so rows that agree on the three real metrics
        // share a rank even if their names differ.
        return nullSafe(a.getTournamentPoints()) == nullSafe(b.getTournamentPoints())
                && nullSafe(a.getPointsDifferential()) == nullSafe(b.getPointsDifferential())
                && java.util.Objects.equals(a.getWinPct(), b.getWinPct());
    }

    private record DivisionKey(Long id, String name) {}
}
