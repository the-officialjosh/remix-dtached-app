package com.dtached.event.application.service;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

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

    // TODO B.4: make scoring configurable (pts per win/tie, forfeit score policy).
    private static final int PTS_WIN  = 3;
    private static final int PTS_TIE  = 1;
    // TODO B.4: define forfeit score policy (currently 0-0, non-forfeit team wins).
    private static final int FORFEIT_WINNER_SCORE = 0;
    private static final int FORFEIT_LOSER_SCORE  = 0;

    private final GameRepository            gameRepository;
    private final StandingsEntryRepository  standingsEntryRepository;
    private final EventRepository           eventRepository;
    private final TeamRepository            teamRepository;
    private final EventDivisionRepository   divisionRepository;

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
                recordForfeitResult(accumulators, homeId, awayId, divisionId, game.getForfeitTeamId());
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

    // ---------------------------------------------------------------------------
    // private helpers
    // ---------------------------------------------------------------------------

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
     * Forfeit: non-forfeit team wins 0-0 (TODO B.4 configurable scores).
     */
    private void recordForfeitResult(
            Map<TeamDivisionKey, Accumulator> acc,
            Long homeId, Long awayId, Long divisionId, Long forfeitTeamId) {

        Accumulator home = acc.computeIfAbsent(new TeamDivisionKey(homeId, divisionId), k -> new Accumulator());
        Accumulator away = acc.computeIfAbsent(new TeamDivisionKey(awayId, divisionId), k -> new Accumulator());

        home.gp++; away.gp++;
        // Scores are 0-0 for forfeits per current policy
        home.pf += FORFEIT_WINNER_SCORE; home.pa += FORFEIT_LOSER_SCORE;
        away.pf += FORFEIT_LOSER_SCORE;  away.pa += FORFEIT_WINNER_SCORE;

        if (forfeitTeamId.equals(homeId)) { home.l++; away.w++; }
        else                              { away.l++; home.w++; }
    }

    // ---------------------------------------------------------------------------
    // inner types
    // ---------------------------------------------------------------------------

    private record TeamDivisionKey(Long teamId, Long divisionId) {}

    private static final class Accumulator {
        int gp, w, l, t, pf, pa;
    }
}
