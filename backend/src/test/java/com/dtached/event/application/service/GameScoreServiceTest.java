package com.dtached.event.application.service;

import com.dtached.event.api.request.StaffGameScoreRequest;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.StaffScoreIdempotency;
import com.dtached.event.domain.enums.GameStatus;
import com.dtached.event.domain.event.GameUpdatedEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.StaffScoreIdempotencyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameScoreServiceTest {

    @Mock
    private GameRepository gameRepository;

    @Mock
    private StaffScoreIdempotencyRepository idempotencyRepository;

    @Mock
    private GameStatusTransitionService transitionService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private GameScoreService service;

    private Game game;
    private StaffGameScoreRequest request;

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setId(42L);
        game.setStatus("LIVE");
        game.setHomeScore(0);
        game.setAwayScore(0);

        request = StaffGameScoreRequest.builder()
                .homeScore(14)
                .awayScore(7)
                .period(2)
                .clockSeconds(600)
                .build();
    }

    @Test
    void applyScore_missingGame_returns404() {
        when(gameRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.applyScore(42L, request, 1L, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void applyScore_happyPath_appliesScoreAndPublishesEvent() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        PublicGameResponse resp = service.applyScore(42L, request, 1L, null);

        assertThat(resp.getHomeScore()).isEqualTo(14);
        assertThat(resp.getAwayScore()).isEqualTo(7);
        assertThat(resp.getPeriod()).isEqualTo(2);
        assertThat(resp.getClockSeconds()).isEqualTo(600);
        assertThat(resp.getLastUpdatedAt()).isNotNull();
        assertThat(resp.getLastScoredAt()).isNotNull();

        ArgumentCaptor<GameUpdatedEvent> captor = ArgumentCaptor.forClass(GameUpdatedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().gameId()).isEqualTo(42L);
        verify(idempotencyRepository, never()).save(any());
    }

    @Test
    void applyScore_noScoreChange_doesNotBumpLastScoredAt() {
        game.setHomeScore(14);
        game.setAwayScore(7);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        PublicGameResponse resp = service.applyScore(42L, request, 1L, null);

        assertThat(resp.getLastUpdatedAt()).isNotNull();
        assertThat(resp.getLastScoredAt()).isNull();
    }

    @Test
    void applyScore_withIdempotencyKey_firstCall_recordsAndApplies() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
        when(idempotencyRepository.findById(any())).thenReturn(Optional.empty());

        service.applyScore(42L, request, 5L, "ref-abc");

        ArgumentCaptor<StaffScoreIdempotency> captor =
                ArgumentCaptor.forClass(StaffScoreIdempotency.class);
        verify(idempotencyRepository).save(captor.capture());
        StaffScoreIdempotency saved = captor.getValue();
        assertThat(saved.getUserId()).isEqualTo(5L);
        assertThat(saved.getKey()).isEqualTo("ref-abc");
        assertThat(saved.getGameId()).isEqualTo(42L);
        assertThat(saved.getRequestHash()).isNotBlank();
        assertThat(saved.getExpiresAt()).isAfter(saved.getCreatedAt());
    }

    @Test
    void applyScore_replayWithMatchingHash_returnsCurrentStateWithoutReapplying() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        // Seed existing record whose hash matches the incoming canonical form.
        StaffScoreIdempotency prior = StaffScoreIdempotency.builder()
                .userId(5L).key("ref-abc").gameId(42L)
                .requestHash(canonicalHash(42L, request))
                .build();
        when(idempotencyRepository.findById(any())).thenReturn(Optional.of(prior));

        PublicGameResponse resp = service.applyScore(42L, request, 5L, "ref-abc");

        assertThat(resp.getId()).isEqualTo(42L);
        verify(gameRepository, never()).save(any());
        verify(idempotencyRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void applyScore_replayWithMismatchedHash_throws409() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        StaffScoreIdempotency prior = StaffScoreIdempotency.builder()
                .userId(5L).key("ref-abc").gameId(42L)
                .requestHash("deadbeef-wrong-hash")
                .build();
        when(idempotencyRepository.findById(any())).thenReturn(Optional.of(prior));

        assertThatThrownBy(() -> service.applyScore(42L, request, 5L, "ref-abc"))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.CONFLICT);

        verify(gameRepository, never()).save(any());
    }

    @Test
    void applyScore_withStatus_delegatesToTransitionService() {
        StaffGameScoreRequest finalizing = StaffGameScoreRequest.builder()
                .homeScore(21).awayScore(14)
                .status("FINAL").reason("Game over")
                .build();

        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
        when(transitionService.transitionTo(any(Game.class), eq(GameStatus.FINAL), eq(9L), eq("Game over")))
                .thenAnswer(inv -> inv.getArgument(0));

        service.applyScore(42L, finalizing, 9L, null);

        verify(transitionService, times(1))
                .transitionTo(any(Game.class), eq(GameStatus.FINAL), eq(9L), eq("Game over"));
    }

    @Test
    void applyScore_withoutStatus_skipsTransitionService() {
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));

        service.applyScore(42L, request, 1L, null);

        verify(transitionService, never()).transitionTo(any(), any(), any(), any());
    }

    // Mirrors the private canonicalization in GameScoreService so replay tests
    // can seed a matching hash without touching the production code.
    private static String canonicalHash(Long gameId, StaffGameScoreRequest req) {
        String canonical = String.join("|",
                String.valueOf(gameId),
                String.valueOf(req.getHomeScore()),
                String.valueOf(req.getAwayScore()),
                String.valueOf(req.getPeriod()),
                String.valueOf(req.getClockSeconds()),
                String.valueOf(req.getStatus()),
                String.valueOf(req.getReason()));
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
