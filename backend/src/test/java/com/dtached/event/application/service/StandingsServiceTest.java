package com.dtached.event.application.service;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventForfeitDefaults;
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Pure Mockito unit test for {@link StandingsService}.
 *
 * <p>All repository calls are mocked; no Spring context is loaded.
 * Issue #736 — Tournament v2 B.1.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StandingsServiceTest {

    private static final Long EVENT_ID = 1L;
    private static final Long HOME_ID  = 10L;
    private static final Long AWAY_ID  = 20L;

    @Mock private GameRepository                  gameRepository;
    @Mock private StandingsEntryRepository        standingsEntryRepository;
    @Mock private EventRepository                 eventRepository;
    @Mock private TeamRepository                  teamRepository;
    @Mock private EventDivisionRepository         divisionRepository;
    @Mock private EventForfeitDefaultsRepository  forfeitDefaultsRepository;
    @Mock private EventTiebreakerConfigRepository tiebreakerConfigRepository;

    @InjectMocks
    private StandingsService service;

    private TournamentEvent event;
    private Team homeTeam;
    private Team awayTeam;

    @BeforeEach
    void setUp() {
        event    = new TournamentEvent(); event.setId(EVENT_ID);
        homeTeam = new Team();            homeTeam.setId(HOME_ID);
        awayTeam = new Team();            awayTeam.setId(AWAY_ID);

        // By default, getReferenceById returns proxy-like mocks
        when(eventRepository.getReferenceById(EVENT_ID)).thenReturn(event);
        when(teamRepository.getReferenceById(HOME_ID)).thenReturn(homeTeam);
        when(teamRepository.getReferenceById(AWAY_ID)).thenReturn(awayTeam);

        // By default, no existing rows
        when(standingsEntryRepository.findByEventIdAndTeamIdAndDivisionId(anyLong(), anyLong(), any()))
                .thenReturn(Optional.empty());
        when(standingsEntryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    // ─── single game, home wins 14-7 ─────────────────────────────────────────

    @Test
    void singleGame_homeWins_standingsCorrect() {
        Game game = buildGame(14, 7, false, null);
        when(gameRepository.findFinalAndForfeitByEventId(EVENT_ID)).thenReturn(List.of(game));

        service.recomputeForEvent(EVENT_ID);

        ArgumentCaptor<StandingsEntry> captor = ArgumentCaptor.forClass(StandingsEntry.class);
        verify(standingsEntryRepository, times(2)).save(captor.capture());

        StandingsEntry homeRow = captor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(HOME_ID)).findFirst().orElseThrow();
        StandingsEntry awayRow = captor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(AWAY_ID)).findFirst().orElseThrow();

        assertThat(homeRow.getGp()).isEqualTo(1);
        assertThat(homeRow.getW()).isEqualTo(1);
        assertThat(homeRow.getL()).isEqualTo(0);
        assertThat(homeRow.getT()).isEqualTo(0);
        assertThat(homeRow.getPf()).isEqualTo(14);
        assertThat(homeRow.getPa()).isEqualTo(7);
        assertThat(homeRow.getPd()).isEqualTo(7);
        assertThat(homeRow.getPts()).isEqualTo(3);
        assertThat(homeRow.getWinPct()).isEqualByComparingTo(BigDecimal.ONE);

        assertThat(awayRow.getGp()).isEqualTo(1);
        assertThat(awayRow.getW()).isEqualTo(0);
        assertThat(awayRow.getL()).isEqualTo(1);
        assertThat(awayRow.getT()).isEqualTo(0);
        assertThat(awayRow.getPf()).isEqualTo(7);
        assertThat(awayRow.getPa()).isEqualTo(14);
        assertThat(awayRow.getPd()).isEqualTo(-7);
        assertThat(awayRow.getPts()).isEqualTo(0);
        assertThat(awayRow.getWinPct()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    // ─── tie 10-10 ────────────────────────────────────────────────────────────

    @Test
    void singleGame_tie_standingsCorrect() {
        Game game = buildGame(10, 10, false, null);
        when(gameRepository.findFinalAndForfeitByEventId(EVENT_ID)).thenReturn(List.of(game));

        service.recomputeForEvent(EVENT_ID);

        ArgumentCaptor<StandingsEntry> captor = ArgumentCaptor.forClass(StandingsEntry.class);
        verify(standingsEntryRepository, times(2)).save(captor.capture());

        for (StandingsEntry row : captor.getAllValues()) {
            assertThat(row.getT()).isEqualTo(1);
            assertThat(row.getW()).isEqualTo(0);
            assertThat(row.getL()).isEqualTo(0);
            assertThat(row.getPts()).isEqualTo(1);
            assertThat(row.getWinPct()).isEqualByComparingTo(new BigDecimal("0.5000"));
        }
    }

    // ─── idempotency ──────────────────────────────────────────────────────────

    @Test
    void idempotency_doubleRecompute_updatesExistingRowsNotDuplicates() {
        Game game = buildGame(14, 7, false, null);
        when(gameRepository.findFinalAndForfeitByEventId(EVENT_ID)).thenReturn(List.of(game));

        // First call — rows don't exist
        service.recomputeForEvent(EVENT_ID);

        // Capture what was saved on first call
        ArgumentCaptor<StandingsEntry> firstCaptor = ArgumentCaptor.forClass(StandingsEntry.class);
        verify(standingsEntryRepository, times(2)).save(firstCaptor.capture());
        StandingsEntry savedHome = firstCaptor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(HOME_ID)).findFirst().orElseThrow();
        StandingsEntry savedAway = firstCaptor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(AWAY_ID)).findFirst().orElseThrow();

        // Second call — rows exist this time
        reset(standingsEntryRepository);
        when(standingsEntryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(standingsEntryRepository.findByEventIdAndTeamIdAndDivisionId(eq(EVENT_ID), eq(HOME_ID), any()))
                .thenReturn(Optional.of(savedHome));
        when(standingsEntryRepository.findByEventIdAndTeamIdAndDivisionId(eq(EVENT_ID), eq(AWAY_ID), any()))
                .thenReturn(Optional.of(savedAway));

        service.recomputeForEvent(EVENT_ID);

        ArgumentCaptor<StandingsEntry> secondCaptor = ArgumentCaptor.forClass(StandingsEntry.class);
        verify(standingsEntryRepository, times(2)).save(secondCaptor.capture());

        // Same entity instances updated, not new ones
        assertThat(secondCaptor.getAllValues()).contains(savedHome, savedAway);
        // Stats should still be w=1 l=0 for home
        StandingsEntry homeRow = secondCaptor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(HOME_ID)).findFirst().orElseThrow();
        assertThat(homeRow.getW()).isEqualTo(1);
    }

    // ─── forfeit ──────────────────────────────────────────────────────────────

    @Test
    void forfeit_forfeitTeamGetsLoss_otherTeamGetsWin() {
        // Home team forfeits — with no config, fallback defaults (20-0) apply.
        Game game = buildGame(0, 0, true, HOME_ID);
        when(gameRepository.findFinalAndForfeitByEventId(EVENT_ID)).thenReturn(List.of(game));
        when(forfeitDefaultsRepository.findByEventId(EVENT_ID)).thenReturn(Optional.empty());

        service.recomputeForEvent(EVENT_ID);

        ArgumentCaptor<StandingsEntry> captor = ArgumentCaptor.forClass(StandingsEntry.class);
        verify(standingsEntryRepository, times(2)).save(captor.capture());

        StandingsEntry homeRow = captor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(HOME_ID)).findFirst().orElseThrow();
        StandingsEntry awayRow = captor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(AWAY_ID)).findFirst().orElseThrow();

        assertThat(homeRow.getW()).isEqualTo(0);
        assertThat(homeRow.getL()).isEqualTo(1);
        assertThat(awayRow.getW()).isEqualTo(1);
        assertThat(awayRow.getL()).isEqualTo(0);
        assertThat(awayRow.getPts()).isEqualTo(3);
        // B.4: default 20-0 forfeit scoring applied.
        assertThat(awayRow.getPf()).isEqualTo(20);
        assertThat(awayRow.getPa()).isEqualTo(0);
        assertThat(homeRow.getPf()).isEqualTo(0);
        assertThat(homeRow.getPa()).isEqualTo(20);
    }

    // ─── B.4: forfeit config overrides defaults ───────────────────────────────

    @Test
    void forfeit_usesConfiguredWinnerScore_whenDefaultsPresent() {
        Game game = buildGame(0, 0, true, AWAY_ID);
        when(gameRepository.findFinalAndForfeitByEventId(EVENT_ID)).thenReturn(List.of(game));

        EventForfeitDefaults cfg = EventForfeitDefaults.builder()
                .forfeitWinnerScore(28)
                .forfeitLoserScore(0)
                .build();
        when(forfeitDefaultsRepository.findByEventId(EVENT_ID)).thenReturn(Optional.of(cfg));

        service.recomputeForEvent(EVENT_ID);

        ArgumentCaptor<StandingsEntry> captor = ArgumentCaptor.forClass(StandingsEntry.class);
        verify(standingsEntryRepository, times(2)).save(captor.capture());

        StandingsEntry homeRow = captor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(HOME_ID)).findFirst().orElseThrow();
        StandingsEntry awayRow = captor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(AWAY_ID)).findFirst().orElseThrow();

        // Away forfeited — home is winner; config says 28-0.
        assertThat(homeRow.getPf()).isEqualTo(28);
        assertThat(homeRow.getPa()).isEqualTo(0);
        assertThat(awayRow.getPf()).isEqualTo(0);
        assertThat(awayRow.getPa()).isEqualTo(28);
        assertThat(homeRow.getW()).isEqualTo(1);
        assertThat(awayRow.getL()).isEqualTo(1);
    }

    @Test
    void forfeit_repositoryFailure_fallsBackToDefaults() {
        Game game = buildGame(0, 0, true, HOME_ID);
        when(gameRepository.findFinalAndForfeitByEventId(EVENT_ID)).thenReturn(List.of(game));
        when(forfeitDefaultsRepository.findByEventId(EVENT_ID))
                .thenThrow(new RuntimeException("db timeout"));

        // Should not propagate — falls back to 20-0 internally.
        service.recomputeForEvent(EVENT_ID);

        ArgumentCaptor<StandingsEntry> captor = ArgumentCaptor.forClass(StandingsEntry.class);
        verify(standingsEntryRepository, times(2)).save(captor.capture());

        StandingsEntry awayRow = captor.getAllValues().stream()
                .filter(r -> r.getTeam().getId().equals(AWAY_ID)).findFirst().orElseThrow();
        assertThat(awayRow.getPf()).isEqualTo(20);
    }

    // ─── non-FINAL statuses excluded ──────────────────────────────────────────

    @Test
    void nonFinalGames_areExcluded_byRepositoryQuery() {
        // The repository filters status — if it returns empty, service produces nothing
        when(gameRepository.findFinalAndForfeitByEventId(EVENT_ID)).thenReturn(List.of());

        service.recomputeForEvent(EVENT_ID);

        verify(standingsEntryRepository, never()).save(any());
    }

    // ─── B.3 #740: computeSeeds + tiebreakers ────────────────────────────────

    @Test
    void computeSeeds_pointsOnly_highestPtsGetsSeedOne() {
        Team t1 = team(100L);
        Team t2 = team(200L);
        Team t3 = team(300L);
        StandingsEntry a = entry(1L, t1, 9, 50, 30);   // 9 pts
        StandingsEntry b = entry(2L, t2, 6, 40, 35);   // 6 pts
        StandingsEntry c = entry(3L, t3, 3, 30, 55);   // 3 pts

        when(standingsEntryRepository.findByEventId(EVENT_ID))
                .thenReturn(List.of(b, c, a)); // intentionally shuffled
        when(tiebreakerConfigRepository.findByEventId(EVENT_ID)).thenReturn(Optional.empty());

        service.computeSeeds(EVENT_ID);

        assertThat(a.getSeed()).isEqualTo(1);
        assertThat(b.getSeed()).isEqualTo(2);
        assertThat(c.getSeed()).isEqualTo(3);
    }

    @Test
    void computeSeeds_tiedOnPoints_pointDifferentialBreaksTie() {
        // Two teams tied at 6pts; PD decides — skip H2H (no games between them).
        Team t1 = team(100L);
        Team t2 = team(200L);
        StandingsEntry a = entry(1L, t1, 6, 30, 30); // pd=0
        StandingsEntry b = entry(2L, t2, 6, 40, 30); // pd=10

        when(standingsEntryRepository.findByEventId(EVENT_ID))
                .thenReturn(List.of(a, b));
        when(tiebreakerConfigRepository.findByEventId(EVENT_ID)).thenReturn(Optional.empty());
        when(gameRepository.findHeadToHeadByEventAndTeams(eq(EVENT_ID), anyLong(), anyLong()))
                .thenReturn(List.of());

        service.computeSeeds(EVENT_ID);

        assertThat(b.getSeed()).isEqualTo(1);
        assertThat(a.getSeed()).isEqualTo(2);
    }

    @Test
    void computeSeeds_tiedOnPointsAndPd_pointsForBreaksTie() {
        Team t1 = team(100L);
        Team t2 = team(200L);
        StandingsEntry a = entry(1L, t1, 6, 30, 30); // pf=30, pd=0
        StandingsEntry b = entry(2L, t2, 6, 40, 40); // pf=40, pd=0

        when(standingsEntryRepository.findByEventId(EVENT_ID))
                .thenReturn(List.of(a, b));
        when(tiebreakerConfigRepository.findByEventId(EVENT_ID)).thenReturn(Optional.empty());
        when(gameRepository.findHeadToHeadByEventAndTeams(eq(EVENT_ID), anyLong(), anyLong()))
                .thenReturn(List.of());

        service.computeSeeds(EVENT_ID);

        assertThat(b.getSeed()).isEqualTo(1);
        assertThat(a.getSeed()).isEqualTo(2);
    }

    @Test
    void computeSeeds_headToHead_winnerBeatsRivalInSameDivision() {
        Team t1 = team(100L);
        Team t2 = team(200L);
        StandingsEntry a = entry(1L, t1, 6, 40, 30); // better record
        StandingsEntry b = entry(2L, t2, 6, 40, 30); // same stats

        // b beat a head-to-head
        Game h2h = new Game();
        h2h.setId(77L);
        h2h.setEvent(event);
        h2h.setHomeTeam(t2);
        h2h.setAwayTeam(t1);
        h2h.setHomeScore(21);
        h2h.setAwayScore(14);
        h2h.setStatus("FINAL");
        h2h.setIsForfeit(false);

        when(standingsEntryRepository.findByEventId(EVENT_ID))
                .thenReturn(List.of(a, b));
        when(tiebreakerConfigRepository.findByEventId(EVENT_ID)).thenReturn(Optional.empty());
        when(gameRepository.findHeadToHeadByEventAndTeams(eq(EVENT_ID), anyLong(), anyLong()))
                .thenReturn(List.of(h2h));

        service.computeSeeds(EVENT_ID);

        assertThat(b.getSeed()).isEqualTo(1);
        assertThat(a.getSeed()).isEqualTo(2);
    }

    @Test
    void computeSeeds_coinFlipIsDeterministic_sameHashOrderingEveryRun() {
        Team t1 = team(100L);
        Team t2 = team(200L);
        // Totally identical records — only COIN_FLIP can separate them.
        StandingsEntry a = entry(1L, t1, 6, 30, 30);
        StandingsEntry b = entry(2L, t2, 6, 30, 30);

        when(standingsEntryRepository.findByEventId(EVENT_ID))
                .thenReturn(List.of(a, b));
        when(tiebreakerConfigRepository.findByEventId(EVENT_ID)).thenReturn(Optional.empty());
        when(gameRepository.findHeadToHeadByEventAndTeams(eq(EVENT_ID), anyLong(), anyLong()))
                .thenReturn(List.of());

        service.computeSeeds(EVENT_ID);
        Integer firstSeedA = a.getSeed();
        Integer firstSeedB = b.getSeed();

        // Reset and re-run — order must match.
        a.setSeed(null);
        b.setSeed(null);
        service.computeSeeds(EVENT_ID);
        assertThat(a.getSeed()).isEqualTo(firstSeedA);
        assertThat(b.getSeed()).isEqualTo(firstSeedB);
        // And the two seeds are distinct 1 and 2.
        assertThat(Set.of(firstSeedA, firstSeedB)).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void computeSeeds_manualOverride_keepsPinnedSeedAndSkipsInAutoNumbering() {
        Team t1 = team(100L);
        Team t2 = team(200L);
        Team t3 = team(300L);

        StandingsEntry pinned = entry(1L, t1, 3, 10, 50);  // worst record
        pinned.setSeed(1);
        pinned.setManualSeedOverride(true);

        StandingsEntry a = entry(2L, t2, 9, 50, 10);       // best record
        StandingsEntry b = entry(3L, t3, 6, 30, 20);

        when(standingsEntryRepository.findByEventId(EVENT_ID))
                .thenReturn(List.of(a, b, pinned));
        when(tiebreakerConfigRepository.findByEventId(EVENT_ID)).thenReturn(Optional.empty());

        service.computeSeeds(EVENT_ID);

        assertThat(pinned.getSeed()).isEqualTo(1); // unchanged
        // Auto assigns starting at 1, skipping 1 (taken), so 2 then 3.
        assertThat(a.getSeed()).isEqualTo(2);
        assertThat(b.getSeed()).isEqualTo(3);
    }

    @Test
    void computeSeeds_respectsConfiguredLadder_pointsForBeforePd() {
        Team t1 = team(100L);
        Team t2 = team(200L);
        // Tied on pts. Under default order, PD wins (a=0, b=10 → b first).
        // Configure POINTS_FOR only: a has pf=60, b has pf=40 → a first.
        StandingsEntry a = entry(1L, t1, 6, 60, 60); // pf=60, pd=0
        StandingsEntry b = entry(2L, t2, 6, 40, 30); // pf=40, pd=10

        when(standingsEntryRepository.findByEventId(EVENT_ID))
                .thenReturn(List.of(a, b));

        EventTiebreakerConfig cfg = new EventTiebreakerConfig();
        cfg.setTiebreakerOrderList(List.of(TiebreakerType.POINTS_FOR, TiebreakerType.COIN_FLIP));
        when(tiebreakerConfigRepository.findByEventId(EVENT_ID)).thenReturn(Optional.of(cfg));

        service.computeSeeds(EVENT_ID);

        assertThat(a.getSeed()).isEqualTo(1);
        assertThat(b.getSeed()).isEqualTo(2);
    }

    @Test
    void computeSeeds_configRepoFailure_fallsBackToDefaultLadder() {
        Team t1 = team(100L);
        Team t2 = team(200L);
        StandingsEntry a = entry(1L, t1, 6, 30, 30);
        StandingsEntry b = entry(2L, t2, 6, 40, 30); // wins on pd

        when(standingsEntryRepository.findByEventId(EVENT_ID)).thenReturn(List.of(a, b));
        when(tiebreakerConfigRepository.findByEventId(EVENT_ID))
                .thenThrow(new RuntimeException("db down"));
        when(gameRepository.findHeadToHeadByEventAndTeams(eq(EVENT_ID), anyLong(), anyLong()))
                .thenReturn(List.of());

        service.computeSeeds(EVENT_ID);

        assertThat(b.getSeed()).isEqualTo(1);
        assertThat(a.getSeed()).isEqualTo(2);
    }

    @Test
    void computeSeeds_empty_noCrash() {
        when(standingsEntryRepository.findByEventId(EVENT_ID)).thenReturn(List.of());

        service.computeSeeds(EVENT_ID);

        verify(standingsEntryRepository, never()).save(any());
    }

    // ─── B.3 #740: overrideSeed ──────────────────────────────────────────────

    @Test
    void overrideSeed_setsSeedAndMarksManual() {
        StandingsEntry row = entry(42L, team(500L), 3, 10, 10);
        when(standingsEntryRepository.findById(42L)).thenReturn(Optional.of(row));

        StandingsEntry result = service.overrideSeed(42L, 1, "admin-call");

        assertThat(result.getSeed()).isEqualTo(1);
        assertThat(result.getManualSeedOverride()).isTrue();
        verify(standingsEntryRepository).save(row);
    }

    @Test
    void overrideSeed_missingEntry_throws() {
        when(standingsEntryRepository.findById(404L)).thenReturn(Optional.empty());

        org.junit.jupiter.api.Assertions.assertThrows(
                EntityNotFoundException.class,
                () -> service.overrideSeed(404L, 1, "oops"));
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    private static Team team(Long id) {
        Team t = new Team();
        t.setId(id);
        return t;
    }

    private static StandingsEntry entry(Long id, Team team, int pts, int pf, int pa) {
        StandingsEntry e = new StandingsEntry();
        e.setId(id);
        e.setTeam(team);
        e.setPts(pts);
        e.setPf(pf);
        e.setPa(pa);
        e.setPd(pf - pa);
        e.setManualSeedOverride(false);
        return e;
    }

    private Game buildGame(int homeScore, int awayScore, boolean isForfeit, Long forfeitTeamId) {
        Game g = new Game();
        g.setId(99L);
        g.setEvent(event);
        g.setHomeTeam(homeTeam);
        g.setAwayTeam(awayTeam);
        g.setHomeScore(homeScore);
        g.setAwayScore(awayScore);
        g.setStatus("FINAL");
        g.setIsForfeit(isForfeit);
        g.setForfeitTeamId(forfeitTeamId);
        return g;
    }
}
