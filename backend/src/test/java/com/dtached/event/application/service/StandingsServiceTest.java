package com.dtached.event.application.service;

import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventForfeitDefaults;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.StandingsEntry;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventForfeitDefaultsRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.StandingsEntryRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;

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

    // ─── helpers ─────────────────────────────────────────────────────────────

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
