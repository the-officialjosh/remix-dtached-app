package com.dtached.event.application.service;

import com.dtached.event.application.event.GameFinalizedEvent;
import com.dtached.event.domain.entity.BracketNode;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.infrastructure.repository.BracketNodeRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.team.domain.entity.Team;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link BracketAdvancementService} — the auto-advance
 * listener that reacts to {@link GameFinalizedEvent} and promotes the
 * winner into its downstream bracket node.
 *
 * <p>Issue #791 — Tournament v2 B.13.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BracketAdvancementServiceTest {

    @Mock private BracketNodeRepository bracketNodeRepository;
    @Mock private GameRepository        gameRepository;

    @InjectMocks
    private BracketAdvancementService service;

    private Team home;
    private Team away;

    @BeforeEach
    void setUp() {
        home = team(10L);
        away = team(20L);
        when(bracketNodeRepository.save(any(BracketNode.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void onGameFinalized_homeWins_advancedIntoEmptyHomeSlot() {
        BracketNode current    = node(1, null);
        BracketNode downstream = node(10, null);
        current.setWinnerAdvancesToNode(downstream);

        Game game = buildGame(21, 14, false, null);
        game.setId(500L);

        when(bracketNodeRepository.findByGameId(500L)).thenReturn(List.of(current));
        when(gameRepository.findById(500L)).thenReturn(Optional.of(game));

        service.onGameFinalized(new GameFinalizedEvent(500L, 1L, "FINAL"));

        assertThat(current.getWinnerTeam()).isEqualTo(home);
        assertThat(downstream.getHomeTeam()).isEqualTo(home);
        assertThat(downstream.getAwayTeam()).isNull();
    }

    @Test
    void onGameFinalized_secondWinner_fillsAwaySlotWhenHomeTaken() {
        Team other = team(30L);
        BracketNode downstream = node(10, null);
        downstream.setHomeTeam(other); // already filled from a prior match

        BracketNode current = node(2, null);
        current.setWinnerAdvancesToNode(downstream);

        Game game = buildGame(7, 21, false, null);
        game.setId(501L);

        when(bracketNodeRepository.findByGameId(501L)).thenReturn(List.of(current));
        when(gameRepository.findById(501L)).thenReturn(Optional.of(game));

        service.onGameFinalized(new GameFinalizedEvent(501L, 1L, "FINAL"));

        assertThat(current.getWinnerTeam()).isEqualTo(away);
        assertThat(downstream.getHomeTeam()).isEqualTo(other);
        assertThat(downstream.getAwayTeam()).isEqualTo(away);
    }

    @Test
    void onGameFinalized_forfeit_nonForfeitingTeamAdvances() {
        BracketNode current    = node(1, null);
        BracketNode downstream = node(10, null);
        current.setWinnerAdvancesToNode(downstream);

        // Home forfeited — away wins.
        Game game = buildGame(0, 0, true, home.getId());
        game.setId(502L);

        when(bracketNodeRepository.findByGameId(502L)).thenReturn(List.of(current));
        when(gameRepository.findById(502L)).thenReturn(Optional.of(game));

        service.onGameFinalized(new GameFinalizedEvent(502L, 1L, "FORFEIT"));

        assertThat(current.getWinnerTeam()).isEqualTo(away);
        assertThat(downstream.getHomeTeam()).isEqualTo(away);
    }

    @Test
    void onGameFinalized_noDownstreamNode_recordsWinnerOnly() {
        BracketNode current = node(1, null); // final round: no advancement
        Game game = buildGame(21, 14, false, null);
        game.setId(503L);

        when(bracketNodeRepository.findByGameId(503L)).thenReturn(List.of(current));
        when(gameRepository.findById(503L)).thenReturn(Optional.of(game));

        service.onGameFinalized(new GameFinalizedEvent(503L, 1L, "FINAL"));

        assertThat(current.getWinnerTeam()).isEqualTo(home);
        verify(bracketNodeRepository, times(1)).save(current); // only current, no downstream
    }

    @Test
    void onGameFinalized_tie_skipsAdvancement() {
        BracketNode current    = node(1, null);
        BracketNode downstream = node(10, null);
        current.setWinnerAdvancesToNode(downstream);

        Game game = buildGame(14, 14, false, null);
        game.setId(504L);

        when(bracketNodeRepository.findByGameId(504L)).thenReturn(List.of(current));
        when(gameRepository.findById(504L)).thenReturn(Optional.of(game));

        service.onGameFinalized(new GameFinalizedEvent(504L, 1L, "FINAL"));

        assertThat(current.getWinnerTeam()).isNull();
        assertThat(downstream.getHomeTeam()).isNull();
        verify(bracketNodeRepository, never()).save(any());
    }

    @Test
    void onGameFinalized_gameNotAttachedToBracket_isNoop() {
        when(bracketNodeRepository.findByGameId(999L)).thenReturn(List.of());

        service.onGameFinalized(new GameFinalizedEvent(999L, 1L, "FINAL"));

        verify(gameRepository, never()).findById(any());
        verify(bracketNodeRepository, never()).save(any());
    }

    @Test
    void onGameFinalized_idempotent_repeatAdvancementIsNoop() {
        BracketNode current    = node(1, null);
        BracketNode downstream = node(10, null);
        downstream.setHomeTeam(home); // winner already placed from a prior run
        current.setWinnerAdvancesToNode(downstream);

        Game game = buildGame(21, 14, false, null);
        game.setId(505L);

        when(bracketNodeRepository.findByGameId(505L)).thenReturn(List.of(current));
        when(gameRepository.findById(505L)).thenReturn(Optional.of(game));

        service.onGameFinalized(new GameFinalizedEvent(505L, 1L, "FINAL"));

        // Winner slot remains home; away slot untouched.
        assertThat(downstream.getHomeTeam()).isEqualTo(home);
        assertThat(downstream.getAwayTeam()).isNull();
    }

    @Test
    void onGameFinalized_listenerSwallowsExceptions() {
        when(bracketNodeRepository.findByGameId(any()))
                .thenThrow(new RuntimeException("db down"));

        // Must not propagate — listener is best-effort.
        service.onGameFinalized(new GameFinalizedEvent(600L, 1L, "FINAL"));
    }

    // ─── helpers ─────────────────────────────────────────────────────────────

    private static Team team(Long id) {
        Team t = new Team();
        t.setId(id);
        return t;
    }

    private BracketNode node(int nodeNumber, Team winner) {
        BracketNode n = new BracketNode();
        n.setNodeNumber(nodeNumber);
        n.setRound(1);
        n.setPositionInRound(nodeNumber);
        n.setWinnerTeam(winner);
        return n;
    }

    private Game buildGame(int homeScore, int awayScore, boolean isForfeit, Long forfeitTeamId) {
        Game g = new Game();
        g.setHomeTeam(home);
        g.setAwayTeam(away);
        g.setHomeScore(homeScore);
        g.setAwayScore(awayScore);
        g.setStatus("FINAL");
        g.setIsForfeit(isForfeit);
        g.setForfeitTeamId(forfeitTeamId);
        return g;
    }
}
