package com.dtached.event.application.service;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Detects scheduling conflicts between games that share the same field and have
 * overlapping time windows.
 *
 * <p>A conflict is defined as two non-terminal games whose
 * {@code [startTime, startTime + durationMinutes)} half-open windows intersect on
 * the same {@code field_id}. Terminal statuses — {@code FINAL}, {@code CANCELLED},
 * {@code FORFEIT}, {@code NO_CONTEST} — are excluded because they cannot produce
 * future conflicts. Active statuses — {@code SCHEDULED}, {@code LIVE},
 * {@code HALFTIME}, {@code POSTPONED} — participate in conflict detection.
 *
 * <h2>Duration convention</h2>
 * <p>The {@code Game} entity currently does not store a duration or end time
 * column. Until a future migration adds {@code duration_minutes}, every existing
 * game is assumed to last {@link #DEFAULT_GAME_DURATION_MINUTES} minutes. The
 * candidate API accepts a caller-supplied {@code durationMinutes} parameter so
 * the admin UI can propose non-default slot lengths without requiring a schema
 * change.
 *
 * <p>Note: this service does not inject {@link GameStatusTransitionService}.
 * Terminal-vs-active membership is derived from the uppercase status string
 * directly, matching how {@code GameRepository} queries filter (see
 * {@code findNonTerminalByEventAndField}).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduleConflictService {

    /** Default assumed length for existing games without an explicit duration column. */
    public static final int DEFAULT_GAME_DURATION_MINUTES = 60;

    private final GameRepository gameRepository;

    /**
     * A pair of non-terminal games that share a field and have overlapping time
     * windows, plus the intersection of those windows for UI display.
     *
     * <p>{@code gameAId} is always the smaller id; this keeps conflict pairs
     * deduplicated across a single scan.
     */
    public record ScheduleConflict(
            Long gameAId,
            Long gameBId,
            Long fieldId,
            LocalDateTime overlapStart,
            LocalDateTime overlapEnd
    ) { }

    /**
     * Scans every non-terminal game on every field within the given event and
     * returns all overlapping pairs. Each pair is reported once (gameA.id less than gameB.id).
     */
    @Transactional(readOnly = true)
    public List<ScheduleConflict> findConflictsForEvent(Long eventId) {
        if (eventId == null) {
            return List.of();
        }
        List<Game> games = gameRepository.findNonTerminalByEvent(eventId);

        // Group by field for pairwise comparison within each field only.
        Map<Long, List<Game>> byField = new HashMap<>();
        for (Game g : games) {
            if (g.getFieldEntity() == null || g.getStartTime() == null) continue;
            byField.computeIfAbsent(g.getFieldEntity().getId(), k -> new ArrayList<>()).add(g);
        }

        List<ScheduleConflict> conflicts = new ArrayList<>();
        for (Map.Entry<Long, List<Game>> entry : byField.entrySet()) {
            List<Game> fieldGames = entry.getValue();
            int n = fieldGames.size();
            for (int i = 0; i < n; i++) {
                Game a = fieldGames.get(i);
                LocalDateTime aStart = a.getStartTime();
                LocalDateTime aEnd = aStart.plusMinutes(DEFAULT_GAME_DURATION_MINUTES);
                for (int j = i + 1; j < n; j++) {
                    Game b = fieldGames.get(j);
                    LocalDateTime bStart = b.getStartTime();
                    LocalDateTime bEnd = bStart.plusMinutes(DEFAULT_GAME_DURATION_MINUTES);
                    if (overlaps(aStart, aEnd, bStart, bEnd)) {
                        Long idA = a.getId();
                        Long idB = b.getId();
                        // normalise ordering so gameAId < gameBId
                        Long first = idA <= idB ? idA : idB;
                        Long second = idA <= idB ? idB : idA;
                        conflicts.add(new ScheduleConflict(
                                first,
                                second,
                                entry.getKey(),
                                maxOf(aStart, bStart),
                                minOf(aEnd, bEnd)
                        ));
                    }
                }
            }
        }
        if (!conflicts.isEmpty()) {
            log.debug("Found {} schedule conflicts for event {}", conflicts.size(), eventId);
        }
        return conflicts;
    }

    /**
     * For a candidate (possibly unsaved) game, returns the list of existing
     * non-terminal games it would overlap with. Used to preview conflicts before
     * committing a schedule change.
     *
     * @param eventId event to scope the query
     * @param fieldId field the candidate would occupy
     * @param startTime candidate start time
     * @param durationMinutes candidate duration (pass {@code <= 0} to use the default)
     * @param excludeGameId nullable; when set, the existing game with this id is
     *                      ignored (useful when checking updates against "all other" games)
     */
    @Transactional(readOnly = true)
    public List<ScheduleConflict> findConflictsForCandidate(
            Long eventId,
            Long fieldId,
            LocalDateTime startTime,
            int durationMinutes,
            Long excludeGameId
    ) {
        if (eventId == null || fieldId == null || startTime == null) {
            return List.of();
        }
        int duration = durationMinutes > 0 ? durationMinutes : DEFAULT_GAME_DURATION_MINUTES;
        LocalDateTime candidateEnd = startTime.plusMinutes(duration);

        List<Game> existing = gameRepository.findNonTerminalByEventAndField(eventId, fieldId, excludeGameId);
        List<ScheduleConflict> conflicts = new ArrayList<>();
        for (Game g : existing) {
            LocalDateTime gStart = g.getStartTime();
            if (gStart == null) continue;
            LocalDateTime gEnd = gStart.plusMinutes(DEFAULT_GAME_DURATION_MINUTES);
            if (overlaps(startTime, candidateEnd, gStart, gEnd)) {
                Long candidateMarker = -1L; // sentinel for the unsaved candidate
                conflicts.add(new ScheduleConflict(
                        candidateMarker,
                        g.getId(),
                        fieldId,
                        maxOf(startTime, gStart),
                        minOf(candidateEnd, gEnd)
                ));
            }
        }
        return conflicts;
    }

    /**
     * Half-open-interval overlap: {@code [aStart, aEnd)} intersects {@code [bStart, bEnd)}
     * iff {@code aStart < bEnd} and {@code bStart < aEnd}. Back-to-back slots where
     * one starts exactly when the other ends do NOT conflict.
     */
    private static boolean overlaps(LocalDateTime aStart, LocalDateTime aEnd,
                                    LocalDateTime bStart, LocalDateTime bEnd) {
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }

    private static LocalDateTime maxOf(LocalDateTime a, LocalDateTime b) {
        return a.isAfter(b) ? a : b;
    }

    private static LocalDateTime minOf(LocalDateTime a, LocalDateTime b) {
        return a.isBefore(b) ? a : b;
    }
}
