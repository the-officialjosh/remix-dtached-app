package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.event.api.request.StaffGameClockRequest;
import com.dtached.event.api.response.PublicGameResponse;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.enums.ClockAction;
import com.dtached.event.domain.event.GameUpdatedEvent;
import com.dtached.event.infrastructure.repository.GameRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GameClockServiceTest {

    @Mock private GameRepository gameRepository;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private AuditService auditService;

    @InjectMocks private GameClockService service;

    private Game game;

    @BeforeEach
    void setUp() {
        game = new Game();
        game.setId(42L);
        game.setStatus("LIVE");
        game.setClockSeconds(800);
        game.setIsClockRunning(false);
        when(gameRepository.findById(42L)).thenReturn(Optional.of(game));
        when(gameRepository.save(any(Game.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void start_setsRunningAndAnchorsStartAt() {
        PublicGameResponse resp = service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.START).build(), 1L);

        assertThat(game.getIsClockRunning()).isTrue();
        assertThat(game.getClockRunningStartAt()).isNotNull();
        assertThat(game.getClockSeconds()).isEqualTo(800); // unchanged
        assertThat(resp.getIsClockRunning()).isTrue();
        verify(eventPublisher).publishEvent(any(GameUpdatedEvent.class));
        verify(auditService).logAction(eq("GAME"), eq(42L), eq("CLOCK_START"), eq(1L), any(), anyString());
    }

    @Test
    void start_whileAlreadyRunning_isIdempotent() {
        game.setIsClockRunning(true);
        java.time.LocalDateTime original = java.time.LocalDateTime.of(2026, 1, 1, 0, 0);
        game.setClockRunningStartAt(original);

        service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.START).build(), 1L);

        assertThat(game.getIsClockRunning()).isTrue();
        assertThat(game.getClockRunningStartAt()).isEqualTo(original);
    }

    @Test
    void pause_stopsRunningAndAppliesProvidedSeconds() {
        game.setIsClockRunning(true);

        service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.PAUSE).clockSeconds(300).build(), 1L);

        assertThat(game.getIsClockRunning()).isFalse();
        assertThat(game.getClockSeconds()).isEqualTo(300);
        assertThat(game.getClockRunningStartAt()).isNull();
    }

    @Test
    void pause_withoutSeconds_preservesExisting() {
        game.setIsClockRunning(true);
        game.setClockSeconds(450);

        service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.PAUSE).build(), 1L);

        assertThat(game.getIsClockRunning()).isFalse();
        assertThat(game.getClockSeconds()).isEqualTo(450);
    }

    @Test
    void reset_snapsToDefaultPeriodDuration() {
        service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.RESET).build(), 1L);

        assertThat(game.getClockSeconds())
                .isEqualTo(GameClockService.DEFAULT_PERIOD_DURATION_SECONDS);
        assertThat(game.getIsClockRunning()).isFalse();
        assertThat(game.getClockRunningStartAt()).isNull();
    }

    @Test
    void set_requiresClockSeconds() {
        assertThatThrownBy(() -> service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.SET).build(), 1L))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.BAD_REQUEST);
    }

    @Test
    void set_overwritesClockSeconds() {
        service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.SET).clockSeconds(0).build(), 1L);

        assertThat(game.getClockSeconds()).isEqualTo(0);
    }

    @Test
    void missingGame_returns404() {
        when(gameRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateClock(99L,
                StaffGameClockRequest.builder().action(ClockAction.PAUSE).build(), 1L))
                .isInstanceOf(ResponseStatusException.class)
                .hasFieldOrPropertyWithValue("statusCode", HttpStatus.NOT_FOUND);
    }

    @Test
    void reset_usesDivisionPeriodDuration_whenConfigured() {
        com.dtached.event.domain.entity.EventDivision div = new com.dtached.event.domain.entity.EventDivision();
        div.setPeriodFormat(com.dtached.event.domain.enums.PeriodFormat.FOUR_QUARTERS);
        div.setPeriodDurationSeconds(480);
        game.setDivision(div);

        service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.RESET).build(), 1L);

        assertThat(game.getClockSeconds()).isEqualTo(480);
        assertThat(game.getIsClockRunning()).isFalse();
    }

    @Test
    void reset_fallsBackToDefault_whenDivisionMissing() {
        game.setDivision(null);

        service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.RESET).build(), 1L);

        assertThat(game.getClockSeconds())
                .isEqualTo(GameClockService.DEFAULT_PERIOD_DURATION_SECONDS);
    }

    @Test
    void projection_exposesIsClockRunning() {
        game.setIsClockRunning(true);

        PublicGameResponse resp = service.updateClock(42L,
                StaffGameClockRequest.builder().action(ClockAction.PAUSE).clockSeconds(600).build(), 1L);

        assertThat(resp.getClockSeconds()).isEqualTo(600);
        assertThat(resp.getIsClockRunning()).isFalse();
    }
}
