package com.dtached.event.application.service;

import com.dtached.event.api.response.DivisionStandingsDTO;
import com.dtached.event.api.response.PublicStandingsResponseDTO;
import com.dtached.event.api.response.StandingsRowDTO;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.mapper.StandingsMapper;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
 * <p>Ranking is dense (1,2,2,4) and computed server-side per division by
 * {@code tournamentPoints DESC, pointsDifferential DESC, winPct DESC,
 * teamName ASC}. When no event id is supplied the service falls back to the
 * most recent published event; {@code 404 no_published_event} when none exist.
 *
 * <p>Issue #748 — Tournament v2 B.5.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PublicStandingsService {

    private final StandingsEntryRepository standingsEntryRepository;
    private final EventRepository eventRepository;
    private final StandingsMapper standingsMapper;

    @Transactional(readOnly = true)
    public PublicStandingsResponseDTO getStandings(Long eventId) {
        TournamentEvent event = resolveEvent(eventId);
        List<StandingsEntry> entries = standingsEntryRepository.findByEventId(event.getId());

        Map<DivisionKey, List<StandingsEntry>> grouped = groupByDivision(entries);
        List<DivisionStandingsDTO> divisions = new ArrayList<>();
        for (Map.Entry<DivisionKey, List<StandingsEntry>> bucket : grouped.entrySet()) {
            divisions.add(buildDivision(bucket.getKey(), bucket.getValue()));
        }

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

    private TournamentEvent resolveEvent(Long eventId) {
        if (eventId != null) {
            return eventRepository.findById(eventId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no_published_event"));
        }
        List<TournamentEvent> published = eventRepository.findByStatusOrderByStartDateDesc("PUBLISHED");
        if (published.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "no_published_event");
        }
        return published.get(0);
    }

    /**
     * Groups entries by division, preserving a deterministic ordering:
     * named divisions first sorted alphabetically, then the null "no-division"
     * bucket last. LinkedHashMap so the service emits divisions in that order.
     */
    private Map<DivisionKey, List<StandingsEntry>> groupByDivision(List<StandingsEntry> entries) {
        Map<DivisionKey, List<StandingsEntry>> grouped = new LinkedHashMap<>();
        // Stable key ordering: named first (by name), then nulls.
        entries.stream()
                .sorted(Comparator.comparing(
                        (StandingsEntry e) -> {
                            EventDivision d = e.getDivision();
                            if (d == null) return "\uffff"; // null sorts last
                            return d.getName() != null ? d.getName() : "";
                        },
                        Comparator.naturalOrder()))
                .forEach(e -> {
                    EventDivision d = e.getDivision();
                    DivisionKey key = d == null
                            ? new DivisionKey(null, null)
                            : new DivisionKey(d.getId(), d.getName());
                    grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(e);
                });
        return grouped;
    }

    private DivisionStandingsDTO buildDivision(DivisionKey key, List<StandingsEntry> bucket) {
        List<StandingsRowDTO> rows = bucket.stream()
                .map(standingsMapper::toRowDTO)
                .sorted(rowComparator())
                .toList();

        // Dense rank (1,2,2,4 for ties on the full tie-break tuple)
        List<StandingsRowDTO> ranked = new ArrayList<>(rows.size());
        StandingsRowDTO prev = null;
        int nextRank = 1;
        int emitted = 0;
        for (StandingsRowDTO row : rows) {
            emitted++;
            int rank = (prev != null && rowsTieForRank(prev, row)) ? prev.getRank() : emitted;
            row.setRank(rank);
            ranked.add(row);
            prev = row;
            nextRank = emitted + 1;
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
        return nullSafe(a.getTournamentPoints()) == nullSafe(b.getTournamentPoints())
                && nullSafe(a.getPointsDifferential()) == nullSafe(b.getPointsDifferential())
                && java.util.Objects.equals(a.getWinPct(), b.getWinPct())
                && java.util.Objects.equals(a.getTeamName(), b.getTeamName());
    }

    private record DivisionKey(Long id, String name) {}
}
