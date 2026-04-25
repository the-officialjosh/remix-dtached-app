package com.dtached.event.application.service;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventTiebreakerConfig;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.TiebreakerType;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventForfeitDefaultsRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.EventTiebreakerConfigRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Computes and persists per-event standings from completed (FINAL/FORFEIT) games.
 *
 * <p>The sole public entry-point is {@link #recomputeForEvent(Long)}, which is
 * called by {@link GameStatusTransitionService} after every FINAL or FORFEIT
 * transition.  It is wrapped in a try/catch in the caller so standings failures
 * never roll back the game-finalization transaction.
 *
 * <p>Issue #736 — Tournament v2 B.1.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StandingsService {

    private static final int PTS_WIN  = 3;
    private static final int PTS_TIE  = 1;

    // Fallback forfeit scoring applied when an event has no row in
    // event_forfeit_defaults (B.4). 20-0 matches the league's default policy.
    static final int DEFAULT_FORFEIT_WINNER_SCORE = 20;
    static final int DEFAULT_FORFEIT_LOSER_SCORE  = 0;

    private final GameRepository                  gameRepository;
    private final StandingsEntryRepository        standingsEntryRepository;
    private final EventRepository                 eventRepository;
    private final TeamRepository                  teamRepository;
    private final EventDivisionRepository         divisionRepository;
    private final EventForfeitDefaultsRepository  forfeitDefaultsRepository;
    private final EventTiebreakerConfigRepository tiebreakerConfigRepository;

    /**
     * Recomputes standings for every team that has a FINAL or FORFEIT game in
     * the given event, then upserts a {@link StandingsEntry} row for each.
     *
     * <p>Existing rows are updated in-place; {@code manualSeedOverride} and
     * {@code seed} are never touched here — they are owned by the seeding workflow
     * (B.4 / future ticket).
     *
     * <p>Teams with no FINAL games whose rows already exist are left alone.
     * TODO: handle row cleanup when game results are reversed (future ticket).
     */
    @Transactional
    public void recomputeForEvent(Long eventId) {
        List<Game> games = gameRepository.findFinalAndForfeitByEventId(eventId);
        log.debug("StandingsService.recomputeForEvent({}): {} completed games", eventId, games.size());

        ForfeitScores forfeitScores = resolveForfeitScores(eventId);

        // Accumulator keyed by (teamId, divisionId)
        Map<TeamDivisionKey, Accumulator> accumulators = new HashMap<>();

        for (Game game : games) {
            Team homeTeam = game.getHomeTeam();
            Team awayTeam = game.getAwayTeam();

            if (homeTeam == null || awayTeam == null) {
                log.warn("Game {} (event {}) missing a team — skipping for standings", game.getId(), eventId);
                continue;
            }

            Long divisionId = game.getDivision() != null ? game.getDivision().getId() : null;
            Long homeId     = homeTeam.getId();
            Long awayId     = awayTeam.getId();

            if (Boolean.TRUE.equals(game.getIsForfeit()) && game.getForfeitTeamId() != null) {
                recordForfeitResult(accumulators, homeId, awayId, divisionId,
                        game.getForfeitTeamId(), forfeitScores);
            } else {
                int homeScore = Objects.requireNonNullElse(game.getHomeScore(), 0);
                int awayScore = Objects.requireNonNullElse(game.getAwayScore(), 0);
                recordResult(accumulators, homeId, awayId, divisionId, homeScore, awayScore);
            }
        }

        // Upsert each accumulator into the DB
        for (Map.Entry<TeamDivisionKey, Accumulator> entry : accumulators.entrySet()) {
            TeamDivisionKey key = entry.getKey();
            Accumulator     acc = entry.getValue();

            Optional<StandingsEntry> existing = standingsEntryRepository
                    .findByEventIdAndTeamIdAndDivisionId(eventId, key.teamId(), key.divisionId());

            StandingsEntry row = existing.orElseGet(() -> {
                TournamentEvent eventRef = eventRepository.getReferenceById(eventId);
                Team            teamRef  = teamRepository.getReferenceById(key.teamId());

                StandingsEntry fresh = StandingsEntry.builder()
                        .event(eventRef)
                        .team(teamRef)
                        .build();

                if (key.divisionId() != null) {
                    EventDivision divRef = divisionRepository.getReferenceById(key.divisionId());
                    fresh.setDivision(divRef);
                }

                return fresh;
            });

            int gp      = acc.gp;
            int w       = acc.w;
            int l       = acc.l;
            int t       = acc.t;
            int pf      = acc.pf;
            int pa      = acc.pa;
            int pd      = pf - pa;
            int pts     = w * PTS_WIN + t * PTS_TIE;
            BigDecimal winPct = gp == 0
                    ? BigDecimal.ZERO
                    : BigDecimal.valueOf(w + 0.5 * t)
                            .divide(BigDecimal.valueOf(gp), 4, RoundingMode.HALF_UP);

            row.setGp(gp);
            row.setW(w);
            row.setL(l);
            row.setT(t);
            row.setPf(pf);
            row.setPa(pa);
            row.setPd(pd);
            row.setPts(pts);
            row.setWinPct(winPct);
            // seed and manualSeedOverride are intentionally NOT overwritten here

            standingsEntryRepository.save(row);
        }

        log.info("StandingsService.recomputeForEvent({}): upserted {} standing rows", eventId, accumulators.size());
    }

    /**
     * Computes and persists seed numbers for every {@link StandingsEntry} in the
     * given event, per division. Seeds are assigned 1..N within each division.
     *
     * <p>Rows with {@code manualSeedOverride = true} retain their current seed and
     * are skipped by the sort. Non-manual rows are sorted by points (DESC) and then
     * by the division's configured tiebreaker ladder (defaults to
     * HEAD_TO_HEAD → POINT_DIFFERENTIAL → POINTS_FOR → COIN_FLIP). Seed numbers
     * already claimed by manual rows are skipped when numbering the rest.
     *
     * <p>Issue #740 — Tournament v2 B.3.
     */
    @Transactional
    public void computeSeeds(Long eventId) {
        List<StandingsEntry> entries = standingsEntryRepository.findByEventId(eventId);
        if (entries.isEmpty()) {
            log.debug("StandingsService.computeSeeds({}): no entries, skipping", eventId);
            return;
        }

        List<TiebreakerType> ladder = resolveTiebreakerLadder(eventId);

        // Group by division id (null division uses key = null).
        // Collectors.groupingBy rejects null keys even with a HashMap supplier,
        // so group manually.
        Map<Long, List<StandingsEntry>> byDivision = new HashMap<>();
        for (StandingsEntry e : entries) {
            Long divId = e.getDivision() == null ? null : e.getDivision().getId();
            byDivision.computeIfAbsent(divId, k -> new java.util.ArrayList<>()).add(e);
        }

        for (Map.Entry<Long, List<StandingsEntry>> divEntry : byDivision.entrySet()) {
            assignSeedsWithinDivision(eventId, divEntry.getValue(), ladder);
        }

        log.info("StandingsService.computeSeeds({}): assigned seeds across {} divisions",
                eventId, byDivision.size());
    }

    /**
     * Manually overrides a team's seed. Sets {@code manualSeedOverride = true} so
     * subsequent {@link #computeSeeds(Long)} runs leave it pinned.
     *
     * <p>The {@code reason} parameter is accepted for audit-log callers (B.6);
     * this service only applies the override — the caller is responsible for the
     * audit write.
     *
     * <p>Issue #740 — Tournament v2 B.3.
     */
    @Transactional
    public StandingsEntry overrideSeed(Long entryId, Integer newSeed, String reason) {
        StandingsEntry row = standingsEntryRepository.findById(entryId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "StandingsEntry not found: id=" + entryId));
        row.setSeed(newSeed);
        row.setManualSeedOverride(Boolean.TRUE);
        StandingsEntry saved = standingsEntryRepository.save(row);
        log.info("StandingsService.overrideSeed({}): seed={} reason={}", entryId, newSeed, reason);
        return saved;
    }

    // ---------------------------------------------------------------------------
    // private helpers
    // ---------------------------------------------------------------------------

    /**
     * Sorts non-manual entries in one division by the configured tiebreaker
     * ladder and assigns seeds 1..N, skipping any seed already pinned by a
     * manual-override row in the same division.
     */
    private void assignSeedsWithinDivision(Long eventId,
                                            List<StandingsEntry> rows,
                                            List<TiebreakerType> ladder) {
        List<StandingsEntry> manual = rows.stream()
                .filter(r -> Boolean.TRUE.equals(r.getManualSeedOverride()))
                .collect(Collectors.toList());
        List<StandingsEntry> auto = rows.stream()
                .filter(r -> !Boolean.TRUE.equals(r.getManualSeedOverride()))
                .collect(Collectors.toList());

        Set<Integer> takenSeeds = manual.stream()
                .map(StandingsEntry::getSeed)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));

        auto.sort(buildComparator(eventId, ladder));

        int nextSeed = 1;
        for (StandingsEntry row : auto) {
            while (takenSeeds.contains(nextSeed)) {
                nextSeed++;
            }
            row.setSeed(nextSeed);
            standingsEntryRepository.save(row);
            nextSeed++;
        }
        // Manual rows are not re-saved here — their seed is owned by overrideSeed.
    }

    private Comparator<StandingsEntry> buildComparator(Long eventId, List<TiebreakerType> ladder) {
        // Primary key: points DESC.
        Comparator<StandingsEntry> cmp = Comparator.comparing(
                (StandingsEntry e) -> e.getPts() == null ? 0 : e.getPts()).reversed();

        for (TiebreakerType tb : ladder) {
            cmp = cmp.thenComparing(tiebreakerComparator(eventId, tb));
        }
        return cmp;
    }

    private Comparator<StandingsEntry> tiebreakerComparator(Long eventId, TiebreakerType tb) {
        return switch (tb) {
            case HEAD_TO_HEAD -> (a, b) -> compareHeadToHead(eventId, a, b);
            case POINT_DIFFERENTIAL -> Comparator.comparingInt(
                    (StandingsEntry e) -> e.getPd() == null ? 0 : e.getPd()).reversed();
            case POINTS_FOR -> Comparator.comparingInt(
                    (StandingsEntry e) -> e.getPf() == null ? 0 : e.getPf()).reversed();
            case COIN_FLIP -> (a, b) -> Integer.compare(
                    coinFlipHash(eventId, teamIdOf(a)),
                    coinFlipHash(eventId, teamIdOf(b)));
        };
    }

    /**
     * Head-to-head comparator for a pair of tied teams. Only meaningful for a
     * 2-team tie — returns 0 (no preference) when either team is null or when
     * there is no FINAL/FORFEIT meeting between them. Caller chains further
     * tiebreakers after this one.
     */
    private int compareHeadToHead(Long eventId, StandingsEntry a, StandingsEntry b) {
        Long teamA = teamIdOf(a);
        Long teamB = teamIdOf(b);
        if (teamA == null || teamB == null || teamA.equals(teamB)) {
            return 0;
        }
        List<Game> h2h = gameRepository.findHeadToHeadByEventAndTeams(eventId, teamA, teamB);
        int aWins = 0, bWins = 0;
        for (Game g : h2h) {
            Long homeId = g.getHomeTeam() == null ? null : g.getHomeTeam().getId();
            Long awayId = g.getAwayTeam() == null ? null : g.getAwayTeam().getId();
            if (homeId == null || awayId == null) continue;

            Long winnerId;
            if (Boolean.TRUE.equals(g.getIsForfeit()) && g.getForfeitTeamId() != null) {
                winnerId = g.getForfeitTeamId().equals(homeId) ? awayId : homeId;
            } else {
                int hs = Objects.requireNonNullElse(g.getHomeScore(), 0);
                int as = Objects.requireNonNullElse(g.getAwayScore(), 0);
                if (hs == as) continue;
                winnerId = hs > as ? homeId : awayId;
            }
            if (winnerId.equals(teamA)) aWins++;
            else if (winnerId.equals(teamB)) bWins++;
        }
        return Integer.compare(bWins, aWins); // more wins first
    }

    /**
     * Deterministic hash over (eventId, teamId) so coin-flip ordering is stable
     * across repeated recompute runs.
     */
    static int coinFlipHash(Long eventId, Long teamId) {
        long e = eventId == null ? 0L : eventId;
        long t = teamId == null ? 0L : teamId;
        return Long.hashCode(e * 1_000_003L + t);
    }

    private static Long teamIdOf(StandingsEntry e) {
        return e.getTeam() == null ? null : e.getTeam().getId();
    }

    /**
     * Loads the event's configured tiebreaker ladder, falling back to the
     * default order when the event has no config row or when the repository
     * call fails.
     */
    private List<TiebreakerType> resolveTiebreakerLadder(Long eventId) {
        try {
            Optional<EventTiebreakerConfig> cfg = tiebreakerConfigRepository.findByEventId(eventId);
            if (cfg.isPresent()) {
                List<TiebreakerType> list = cfg.get().getTiebreakerOrderList();
                if (!list.isEmpty()) return list;
            }
        } catch (Exception ex) {
            log.warn("Failed to load tiebreaker config for event {} — using defaults", eventId, ex);
        }
        return defaultLadder();
    }

    private static List<TiebreakerType> defaultLadder() {
        return Arrays.asList(
                TiebreakerType.HEAD_TO_HEAD,
                TiebreakerType.POINT_DIFFERENTIAL,
                TiebreakerType.POINTS_FOR,
                TiebreakerType.COIN_FLIP);
    }

    private void recordResult(
            Map<TeamDivisionKey, Accumulator> acc,
            Long homeId, Long awayId, Long divisionId,
            int homeScore, int awayScore) {

        Accumulator home = acc.computeIfAbsent(new TeamDivisionKey(homeId, divisionId), k -> new Accumulator());
        Accumulator away = acc.computeIfAbsent(new TeamDivisionKey(awayId, divisionId), k -> new Accumulator());

        home.gp++; away.gp++;
        home.pf += homeScore; home.pa += awayScore;
        away.pf += awayScore; away.pa += homeScore;

        if (homeScore > awayScore)      { home.w++; away.l++; }
        else if (awayScore > homeScore) { away.w++; home.l++; }
        else                            { home.t++; away.t++; }
    }

    /**
     * Applies the forfeit scoring policy: the non-forfeiting team gets the
     * configured winner score as PF and the forfeiting team gets it as PA.
     */
    private void recordForfeitResult(
            Map<TeamDivisionKey, Accumulator> acc,
            Long homeId, Long awayId, Long divisionId, Long forfeitTeamId,
            ForfeitScores scores) {

        Accumulator home = acc.computeIfAbsent(new TeamDivisionKey(homeId, divisionId), k -> new Accumulator());
        Accumulator away = acc.computeIfAbsent(new TeamDivisionKey(awayId, divisionId), k -> new Accumulator());

        home.gp++; away.gp++;

        if (forfeitTeamId.equals(homeId)) {
            // Home forfeited — away team is the winner.
            home.l++; away.w++;
            home.pf += scores.loserScore();  home.pa += scores.winnerScore();
            away.pf += scores.winnerScore(); away.pa += scores.loserScore();
        } else {
            // Away forfeited — home team is the winner.
            away.l++; home.w++;
            away.pf += scores.loserScore();  away.pa += scores.winnerScore();
            home.pf += scores.winnerScore(); home.pa += scores.loserScore();
        }
    }

    /**
     * Loads the event's forfeit scoring config; falls back to 20-0 when no
     * row exists. Best-effort read — a repository failure is logged and the
     * default is used so standings recompute still completes.
     */
    private ForfeitScores resolveForfeitScores(Long eventId) {
        try {
            return forfeitDefaultsRepository.findByEventId(eventId)
                    .map(cfg -> new ForfeitScores(cfg.getForfeitWinnerScore(), cfg.getForfeitLoserScore()))
                    .orElse(new ForfeitScores(DEFAULT_FORFEIT_WINNER_SCORE, DEFAULT_FORFEIT_LOSER_SCORE));
        } catch (Exception ex) {
            log.warn("Failed to load forfeit defaults for event {} — using {}-{} fallback",
                    eventId, DEFAULT_FORFEIT_WINNER_SCORE, DEFAULT_FORFEIT_LOSER_SCORE, ex);
            return new ForfeitScores(DEFAULT_FORFEIT_WINNER_SCORE, DEFAULT_FORFEIT_LOSER_SCORE);
        }
    }

    // ---------------------------------------------------------------------------
    // inner types
    // ---------------------------------------------------------------------------

    private record TeamDivisionKey(Long teamId, Long divisionId) {}

    private record ForfeitScores(int winnerScore, int loserScore) {}

    private static final class Accumulator {
        int gp, w, l, t, pf, pa;
    }
}
