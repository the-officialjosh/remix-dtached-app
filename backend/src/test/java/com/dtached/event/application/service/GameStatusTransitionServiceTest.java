package com.dtached.event.application.service;

import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GameStatusHistory;
import com.dtached.event.domain.enums.GameStatus;
import com.dtached.event.domain.exception.InvalidStateTransitionException;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameStatusHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GameStatusTransitionServiceTest {

    @Mock
    private GameRepository gameRepository;

    @Mock
    private GameStatusHistoryRepository gameStatusHistoryRepository;

    @Mock
    private StandingsService standingsService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private GameStatusTransitionService service;

    private Game scheduledGame;

    @BeforeEach
    void setUp() {
        scheduledGame = new Game();
        scheduledGame.setStatus("SCHEDULED");
    }

    // ─── canTransition — valid transitions ───────────────────────────────────

    @Test
    void canTransition_scheduledToLive_isAllowed() {
        assertThat(service.canTransition(GameStatus.SCHEDULED, GameStatus.LIVE)).isTrue();
    }

    @Test
    void canTransition_scheduledToPostponed_isAllowed() {
        assertThat(service.canTransition(GameStatus.SCHEDULED, GameStatus.POSTPONED)).isTrue();
    }

    @Test
    void canTransition_scheduledToCancelled_isAllowed() {
        assertThat(service.canTransition(GameStatus.SCHEDULED, GameStatus.CANCELLED)).isTrue();
    }

    @Test
    void canTransition_scheduledToForfeit_isAllowed() {
        assertThat(service.canTransition(GameStatus.SCHEDULED, GameStatus.FORFEIT)).isTrue();
    }

    @Test
    void canTransition_scheduledToNoContest_isAllowed() {
        assertThat(service.canTransition(GameStatus.SCHEDULED, GameStatus.NO_CONTEST)).isTrue();
    }

    @Test
    void canTransition_liveToHalftime_isAllowed() {
        assertThat(service.canTransition(GameStatus.LIVE, GameStatus.HALFTIME)).isTrue();
    }

    @Test
    void canTransition_liveToFinal_isAllowed() {
        assertThat(service.canTransition(GameStatus.LIVE, GameStatus.FINAL)).isTrue();
    }

    @Test
    void canTransition_liveToPostponed_isAllowed() {
        assertThat(service.canTransition(GameStatus.LIVE, GameStatus.POSTPONED)).isTrue();
    }

    @Test
    void canTransition_liveToCancelled_isAllowed() {
        assertThat(service.canTransition(GameStatus.LIVE, GameStatus.CANCELLED)).isTrue();
    }

    @Test
    void canTransition_liveToForfeit_isAllowed() {
        assertThat(service.canTransition(GameStatus.LIVE, GameStatus.FORFEIT)).isTrue();
    }

    @Test
    void canTransition_liveToNoContest_isAllowed() {
        assertThat(service.canTransition(GameStatus.LIVE, GameStatus.NO_CONTEST)).isTrue();
    }

    @Test
    void canTransition_halftimeToLive_isAllowed() {
        assertThat(service.canTransition(GameStatus.HALFTIME, GameStatus.LIVE)).isTrue();
    }

    @Test
    void canTransition_halftimeToFinal_isAllowed() {
        assertThat(service.canTransition(GameStatus.HALFTIME, GameStatus.FINAL)).isTrue();
    }

    @Test
    void canTransition_halftimeToPostponed_isAllowed() {
        assertThat(service.canTransition(GameStatus.HALFTIME, GameStatus.POSTPONED)).isTrue();
    }

    @Test
    void canTransition_halftimeToCancelled_isAllowed() {
        assertThat(service.canTransition(GameStatus.HALFTIME, GameStatus.CANCELLED)).isTrue();
    }

    @Test
    void canTransition_halftimeToForfeit_isAllowed() {
        assertThat(service.canTransition(GameStatus.HALFTIME, GameStatus.FORFEIT)).isTrue();
    }

    @Test
    void canTransition_halftimeToNoContest_isAllowed() {
        assertThat(service.canTransition(GameStatus.HALFTIME, GameStatus.NO_CONTEST)).isTrue();
    }

    @Test
    void canTransition_postponedToScheduled_isAllowed() {
        assertThat(service.canTransition(GameStatus.POSTPONED, GameStatus.SCHEDULED)).isTrue();
    }

    @Test
    void canTransition_postponedToCancelled_isAllowed() {
        assertThat(service.canTransition(GameStatus.POSTPONED, GameStatus.CANCELLED)).isTrue();
    }

    // ─── canTransition — invalid transitions ─────────────────────────────────

    @Test
    void canTransition_scheduledToHalftime_isForbidden() {
        assertThat(service.canTransition(GameStatus.SCHEDULED, GameStatus.HALFTIME)).isFalse();
    }

    @Test
    void canTransition_scheduledToFinal_isForbidden() {
        assertThat(service.canTransition(GameStatus.SCHEDULED, GameStatus.FINAL)).isFalse();
    }

    @Test
    void canTransition_finalToLive_isForbidden() {
        assertThat(service.canTransition(GameStatus.FINAL, GameStatus.LIVE)).isFalse();
    }

    @Test
    void canTransition_liveToScheduled_isForbidden() {
        assertThat(service.canTransition(GameStatus.LIVE, GameStatus.SCHEDULED)).isFalse();
    }

    @Test
    void canTransition_cancelledToLive_isForbidden() {
        assertThat(service.canTransition(GameStatus.CANCELLED, GameStatus.LIVE)).isFalse();
    }

    // ─── validateTransition ───────────────────────────────────────────────────

    @Test
    void validateTransition_invalidThrowsWithBothStatusNames() {
        assertThatThrownBy(() -> service.validateTransition(GameStatus.FINAL, GameStatus.LIVE))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("FINAL")
                .hasMessageContaining("LIVE");
    }

    @Test
    void validateTransition_validDoesNotThrow() {
        service.validateTransition(GameStatus.SCHEDULED, GameStatus.LIVE); // no exception
    }

    // ─── transitionTo — happy path ────────────────────────────────────────────

    @Test
    void transitionTo_scheduledToLive_updatesStatusAndPersistsHistory() {
        Game game = new Game();
        game.setStatus("SCHEDULED");
        when(gameRepository.save(game)).thenReturn(game);

        service.transitionTo(game, GameStatus.LIVE, 42L, "kick-off");

        assertThat(game.getStatus()).isEqualTo("LIVE");
        assertThat(game.getLastUpdatedAt()).isNotNull();

        ArgumentCaptor<GameStatusHistory> historyCaptor = ArgumentCaptor.forClass(GameStatusHistory.class);
        verify(gameStatusHistoryRepository).save(historyCaptor.capture());

        GameStatusHistory saved = historyCaptor.getValue();
        assertThat(saved.getFromStatus()).isEqualTo("SCHEDULED");
        assertThat(saved.getToStatus()).isEqualTo("LIVE");
        assertThat(saved.getReason()).isEqualTo("kick-off");
        assertThat(saved.getChangedByUserId()).isEqualTo(42L);
    }

    // ─── transitionTo — idempotent ────────────────────────────────────────────

    @Test
    void transitionTo_idempotentSameStatus_noHistoryRowAndNoStatusChange() {
        Game game = new Game();
        game.setStatus("FINAL");

        Game result = service.transitionTo(game, GameStatus.FINAL, 1L, "duplicate call");

        assertThat(result.getStatus()).isEqualTo("FINAL");
        verify(gameStatusHistoryRepository, never()).save(any());
        verify(gameRepository, never()).save(any());
    }

    // ─── transitionTo — invalid transition ───────────────────────────────────

    @Test
    void transitionTo_invalidTransition_throwsAndNothingPersisted() {
        Game game = new Game();
        game.setStatus("CANCELLED");

        assertThatThrownBy(() -> service.transitionTo(game, GameStatus.LIVE, 1L, "bad call"))
                .isInstanceOf(InvalidStateTransitionException.class);

        verify(gameRepository, never()).save(any());
        verify(gameStatusHistoryRepository, never()).save(any());
    }
}
