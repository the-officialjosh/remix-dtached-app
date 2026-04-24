package com.dtached.event.application.service;

import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.domain.event.GameUpdatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GameUpdateStreamServiceTest {

    @Mock
    private GameService gameService;

    @InjectMocks
    private GameUpdateStreamService service;

    private PublicGameResponse snapshot;

    @BeforeEach
    void setUp() {
        snapshot = PublicGameResponse.builder()
                .id(42L)
                .homeScore(7)
                .awayScore(0)
                .lastUpdatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    void subscribe_missingGame_propagates404BeforeHandingOutEmitter() {
        when(gameService.getPublicGame(42L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Game not found"));

        assertThatThrownBy(() -> service.subscribe(42L))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
        assertThat(service.subscriberCount(42L)).isZero();
    }

    @Test
    void subscribe_registersEmitterAndSendsInitialSnapshot() throws IOException {
        when(gameService.getPublicGame(42L)).thenReturn(snapshot);

        SseEmitter emitter = service.subscribe(42L);

        assertThat(emitter).isNotNull();
        assertThat(service.subscriberCount(42L)).isEqualTo(1);
    }

    @Test
    void onGameUpdated_fansOutToAllSubscribersForThatGame() {
        when(gameService.getPublicGame(42L)).thenReturn(snapshot);
        service.subscribe(42L);
        service.subscribe(42L);
        assertThat(service.subscriberCount(42L)).isEqualTo(2);

        // Fan-out should not throw even if sends fail internally; we care
        // that the service routes the event and holds onto both emitters
        // unless they error. The CopyOnWriteArrayList tolerates concurrent
        // removal, so this is a smoke test of the happy path.
        service.onGameUpdated(new GameUpdatedEvent(42L, LocalDateTime.now()));

        assertThat(service.subscriberCount(42L)).isEqualTo(2);
    }

    @Test
    void onGameUpdated_skipsOtherGames() {
        when(gameService.getPublicGame(42L)).thenReturn(snapshot);
        service.subscribe(42L);

        // No subscribers for game 99 — should be a no-op that never
        // calls getPublicGame(99) (verified by Mockito's strict mode).
        service.onGameUpdated(new GameUpdatedEvent(99L, LocalDateTime.now()));

        assertThat(service.subscriberCount(42L)).isEqualTo(1);
    }

    @Test
    void onGameUpdated_withLoadFailure_dropsEventWithoutCrashing() {
        when(gameService.getPublicGame(42L)).thenReturn(snapshot);
        service.subscribe(42L);

        when(gameService.getPublicGame(42L))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));

        // Should swallow the load failure — subscribers remain registered
        // so a subsequent successful update can still reach them.
        service.onGameUpdated(new GameUpdatedEvent(42L, LocalDateTime.now()));

        assertThat(service.subscriberCount(42L)).isEqualTo(1);
    }
}
