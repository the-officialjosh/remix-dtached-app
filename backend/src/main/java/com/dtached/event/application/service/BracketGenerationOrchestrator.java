package com.dtached.event.application.service;

import com.dtached.event.domain.entity.Bracket;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.enums.BracketType;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Admin-facing orchestration glue that wires the B.1/B.3 seeding pipeline
 * into the B.8–B.10 bracket generators.
 *
 * <p>Two entry-points:
 * <ul>
 *   <li>{@link #recomputeStandingsAndSeeds(Long)} — recalculates standings
 *       from FINAL/FORFEIT games and re-runs the tiebreaker ladder so seed
 *       columns are fresh.</li>
 *   <li>{@link #generateBracket(Long, BracketType, List)} — dispatches to
 *       the right generator. When {@code seededTeamIds} is {@code null}
 *       (or empty), seeds are derived from {@link StandingsEntry} rows
 *       ordered by the {@code seed} column.</li>
 * </ul>
 *
 * <p>Issue #774 — Tournament v2 B.11.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BracketGenerationOrchestrator {

    private final StandingsService                        standingsService;
    private final StandingsEntryRepository                standingsEntryRepository;
    private final SingleEliminationBracketGeneratorService singleElim;
    private final DoubleEliminationBracketGeneratorService doubleElim;
    private final ConsolationBracketGeneratorService       consolation;

    @Transactional
    public List<StandingsEntry> recomputeStandingsAndSeeds(Long eventId) {
        standingsService.recomputeForEvent(eventId);
        standingsService.computeSeeds(eventId);
        List<StandingsEntry> rows = standingsEntryRepository.findByEventId(eventId);
        log.info("BracketGenerationOrchestrator.recomputeStandingsAndSeeds({}): {} rows",
                eventId, rows.size());
        return rows;
    }

    @Transactional
    public Bracket generateBracket(Long eventId,
                                   BracketType bracketType,
                                   List<Long> seededTeamIds) {
        if (bracketType == null) {
            throw new IllegalArgumentException("bracketType is required");
        }
        List<Long> seeds = (seededTeamIds == null || seededTeamIds.isEmpty())
                ? deriveSeedsFromStandings(eventId)
                : seededTeamIds;

        log.info("BracketGenerationOrchestrator.generateBracket(event={}, type={}, seedCount={})",
                eventId, bracketType, seeds.size());

        return switch (bracketType) {
            case SINGLE_ELIM -> singleElim.generate(eventId, seeds);
            case DOUBLE_ELIM -> doubleElim.generate(eventId, seeds);
            case CONSOLATION -> consolation.generate(eventId, seeds);
        };
    }

    private List<Long> deriveSeedsFromStandings(Long eventId) {
        List<StandingsEntry> rows = standingsEntryRepository.findByEventId(eventId);
        if (rows.isEmpty()) {
            throw new EntityNotFoundException(
                    "No standings rows for event " + eventId + " — recompute first");
        }
        return rows.stream()
                .filter(r -> r.getSeed() != null && r.getTeam() != null)
                .sorted(Comparator.comparingInt(StandingsEntry::getSeed))
                .map(r -> r.getTeam().getId())
                .toList();
    }
}
