package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.request.ScoreCorrectionRequest;
import com.dtached.event.api.response.ScoreCorrectionResponse;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.GamePlay;
import com.dtached.event.domain.entity.GameScoreCorrection;
import com.dtached.event.domain.enums.PlayType;
import com.dtached.event.domain.event.GameUpdatedEvent;
import com.dtached.event.infrastructure.repository.GamePlayRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.GameScoreCorrectionRepository;
import com.dtached.team.domain.entity.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScoreCorrectionServiceTest {

    @Mock private GameRepository gameRepository;
    @Mock private GamePlayRepository gamePlayRepository;
    @Mock private GameScoreCorrectionRepository correctionRepository;
    @Mock private UserRepository userRepository;
    @Mock private PlayByPlayService playByPlayService;
    @Mock private AuditService auditService;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks private ScoreCorrectionService service;

    private User user;
    private Team homeTeam;
    private Game game;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(7L);
        homeTeam = new Team();
        homeTeam.setId(20L);
        Team awayTeam = new Team();
        awayTeam.setId(21L);
        game = new Game();
        game.setId(42L);
        game.setHomeTeam(homeTeam);
        game.setAwayTeam(awayTeam);
        game.setHomeScore(14);
        game.setAwayScore(7);
    }

    @Test
    void applyCorrection_firstTime_persistsCorrectionAndReversalPlayAndAudit() {
        ScoreCorrectionRequest req = ScoreCorrectionRequest.builder()
                .newHomeScore(13)
                .newAwayScore(7)
                .reason("Miscounted TD — was actually 2-point")
                .idempotencyKey("client-abc-1")
                .build();

        when(correctionRepository.findByCorrectedBy_IdAndIdempotencyKey(7L, "client-abc-1"))
                .thenReturn(Optional.empty());
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(correctionRepository.save(any(GameScoreCorrection.class)))
                .thenAnswer(inv -> {
                    GameScoreCorrection c = inv.getArgument(0);
                    c.setId(100L);
                    return c;
                });
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        ScoreCorrectionResponse res = service.applyCorrection(42L, req, 7L);

        assertThat(res.getCorrectionId()).isEqualTo(100L);
        assertThat(res.isIdempotentReplay()).isFalse();
        assertThat(res.getPreviousHomeScore()).isEqualTo(14);
        assertThat(res.getNewHomeScore()).isEqualTo(13);

        ArgumentCaptor<GameScoreCorrection> correctionCaptor =
                ArgumentCaptor.forClass(GameScoreCorrection.class);
        verify(correctionRepository).save(correctionCaptor.capture());
        GameScoreCorrection saved = correctionCaptor.getValue();
        assertThat(saved.getReason()).isEqualTo("Miscounted TD — was actually 2-point");
        assertThat(saved.getIdempotencyKey()).isEqualTo("client-abc-1");
        assertThat(saved.getPreviousHomeScore()).isEqualTo(14);
        assertThat(saved.getNewHomeScore()).isEqualTo(13);

        // Reversal play recorded on game_play (no pinned play → home team default)
        verify(playByPlayService).recordPlay(
                eq(game), eq(homeTeam), eq(PlayType.PENALTY),
                anyString(), eq(13), eq(7), eq(user));

        // Audit + event
        verify(auditService).logAction(
                eq("GAME"), eq(42L), eq("SCORE_CORRECTION"),
                eq(7L), any(), anyString());
        verify(eventPublisher).publishEvent(any(GameUpdatedEvent.class));

        // Game mutated
        assertThat(game.getHomeScore()).isEqualTo(13);
        assertThat(game.getLastScoredAt()).isNotNull();
    }

    @Test
    void applyCorrection_idempotentReplay_returnsPriorWithoutMutating() {
        GameScoreCorrection prior = GameScoreCorrection.builder()
                .game(game)
                .previousHomeScore(14)
                .previousAwayScore(7)
                .newHomeScore(13)
                .newAwayScore(7)
                .reason("prev")
                .correctedBy(user)
                .idempotencyKey("client-abc-1")
                .build();
        prior.setId(99L);
        when(correctionRepository.findByCorrectedBy_IdAndIdempotencyKey(7L, "client-abc-1"))
                .thenReturn(Optional.of(prior));

        ScoreCorrectionRequest req = ScoreCorrectionRequest.builder()
                .newHomeScore(13).newAwayScore(7)
                .reason("prev").idempotencyKey("client-abc-1").build();

        ScoreCorrectionResponse res = service.applyCorrection(42L, req, 7L);

        assertThat(res.isIdempotentReplay()).isTrue();
        assertThat(res.getCorrectionId()).isEqualTo(99L);
        verify(gameRepository, never()).save(any());
        verify(correctionRepository, never()).save(any());
        verify(playByPlayService, never()).recordPlay(any(), any(), any(), any(), anyInt(), anyInt(), any());
        verify(auditService, never()).logAction(anyString(), anyLong(), anyString(), anyLong(), any(), anyString());
        verify(eventPublisher, never()).publishEvent(any(GameUpdatedEvent.class));
    }

    @Test
    void applyCorrection_idempotentReplayAcrossDifferentGame_returns409() {
        Game otherGame = new Game();
        otherGame.setId(999L);
        GameScoreCorrection prior = GameScoreCorrection.builder()
                .game(otherGame)
                .idempotencyKey("dup").correctedBy(user)
                .previousHomeScore(0).previousAwayScore(0)
                .newHomeScore(0).newAwayScore(0).reason("x")
                .build();
        prior.setId(1L);
        when(correctionRepository.findByCorrectedBy_IdAndIdempotencyKey(7L, "dup"))
                .thenReturn(Optional.of(prior));

        ScoreCorrectionRequest req = ScoreCorrectionRequest.builder()
                .newHomeScore(1).newAwayScore(0)
                .reason("r").idempotencyKey("dup").build();

        assertThatThrownBy(() -> service.applyCorrection(42L, req, 7L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("different game");
    }

    @Test
    void applyCorrection_missingGame_returns404() {
        when(correctionRepository.findByCorrectedBy_IdAndIdempotencyKey(7L, "k"))
                .thenReturn(Optional.empty());
        when(gameRepository.findById(42L)).thenReturn(Optional.empty());

        ScoreCorrectionRequest req = ScoreCorrectionRequest.builder()
                .newHomeScore(1).newAwayScore(0)
                .reason("r").idempotencyKey("k").build();

        assertThatThrownBy(() -> service.applyCorrection(42L, req, 7L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Game not found");
    }

    @Test
    void applyCorrection_playIdFromOtherGame_returns400() {
        Game otherGame = new Game();
        otherGame.setId(999L);
        GamePlay play = new GamePlay();
        play.setId(500L);
        play.setGame(otherGame);

        when(correctionRepository.findByCorrectedBy_IdAndIdempotencyKey(7L, "k"))
                .thenReturn(Optional.empty());
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gamePlayRepository.findById(500L)).thenReturn(Optional.of(play));

        ScoreCorrectionRequest req = ScoreCorrectionRequest.builder()
                .playId(500L).newHomeScore(1).newAwayScore(0)
                .reason("r").idempotencyKey("k").build();

        assertThatThrownBy(() -> service.applyCorrection(42L, req, 7L))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("does not belong");
    }

    @Test
    void applyCorrection_pinnedPlay_reversalAttributedToPinnedTeam() {
        Team scoringTeam = new Team();
        scoringTeam.setId(31L);
        GamePlay play = new GamePlay();
        play.setId(501L);
        play.setGame(game);
        play.setTeam(scoringTeam);

        when(correctionRepository.findByCorrectedBy_IdAndIdempotencyKey(7L, "k"))
                .thenReturn(Optional.empty());
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gamePlayRepository.findById(501L)).thenReturn(Optional.of(play));
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(correctionRepository.save(any(GameScoreCorrection.class)))
                .thenAnswer(inv -> { GameScoreCorrection c = inv.getArgument(0); c.setId(102L); return c; });
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        ScoreCorrectionRequest req = ScoreCorrectionRequest.builder()
                .playId(501L).newHomeScore(13).newAwayScore(7)
                .reason("r").idempotencyKey("k").build();

        service.applyCorrection(42L, req, 7L);

        verify(playByPlayService).recordPlay(
                eq(game), eq(scoringTeam), eq(PlayType.PENALTY),
                anyString(), eq(13), eq(7), eq(user));
    }
}
