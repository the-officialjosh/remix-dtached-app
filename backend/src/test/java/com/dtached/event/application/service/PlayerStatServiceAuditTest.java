package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserEventScopeRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.request.UpdatePlayerStatRequest;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.PlayerGameStat;
import com.dtached.event.infrastructure.mapper.PlayerGameStatMapper;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.PlayerGameStatRepository;
import com.dtached.event.infrastructure.repository.StatDefinitionRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.shared.domain.enums.UserRole;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * E.6 / #770 — every stat correction (PUT) and stat deletion writes a
 * best-effort audit_log row carrying the previous value.
 */
@ExtendWith(MockitoExtension.class)
class PlayerStatServiceAuditTest {

    @Mock private PlayerGameStatRepository statRepository;
    @Mock private GameRepository gameRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private StatDefinitionRepository statDefinitionRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserEventScopeRepository scopeRepository;
    @Mock private PlayerGameStatMapper mapper;
    @Mock private TeamStatAggregationService teamStatAggregationService;
    @Mock private AuditService auditService;

    @InjectMocks private PlayerStatService service;

    @Test
    void update_writesAuditLogWithPreviousValue() {
        Long gameId = 99L;
        Long statId = 11L;

        Game game = Game.builder().build();
        game.setId(gameId);
        PlayerGameStat existing = PlayerGameStat.builder().game(game).value(1).build();
        existing.setId(statId);

        User caller = User.builder().email("admin@x.io").role(UserRole.ADMIN).build();
        caller.setId(7L);

        when(statRepository.findById(statId)).thenReturn(Optional.of(existing));
        when(userRepository.findByEmail("admin@x.io")).thenReturn(Optional.of(caller));
        when(statRepository.save(any(PlayerGameStat.class))).thenAnswer(inv -> inv.getArgument(0));
        when(statRepository.findByGameIdHydrated(gameId)).thenReturn(List.of(existing));

        UpdatePlayerStatRequest req = UpdatePlayerStatRequest.builder()
                .value(3).reason("scorer typo").build();

        service.update(gameId, statId, req, "admin@x.io");

        ArgumentCaptor<Map<String, Object>> previous = ArgumentCaptor.forClass(Map.class);
        verify(auditService).logAction(
                eq("PLAYER_GAME_STAT"),
                eq(statId),
                eq("STAT_UPDATED"),
                eq(7L),
                previous.capture(),
                contains("1 -> 3"));
        assertThat(previous.getValue()).containsEntry("value", 1);
        assertThat(previous.getValue()).containsEntry("reason", "scorer typo");

        // Rollup must run after the value mutation, in the same transaction.
        verify(teamStatAggregationService).recalculate(gameId);
    }

    @Test
    void softDelete_writesAuditLogAndRecalculates() {
        Long gameId = 50L;
        Long statId = 22L;
        Game game = Game.builder().build();
        game.setId(gameId);
        PlayerGameStat existing = PlayerGameStat.builder().game(game).value(4).build();
        existing.setId(statId);

        User caller = User.builder().email("staff@x.io").role(UserRole.STAFF).build();
        caller.setId(8L);

        when(statRepository.findById(statId)).thenReturn(Optional.of(existing));
        when(userRepository.findByEmail("staff@x.io")).thenReturn(Optional.of(caller));
        when(statRepository.save(any(PlayerGameStat.class))).thenAnswer(inv -> inv.getArgument(0));

        service.softDelete(statId, "staff@x.io");

        verify(auditService).logAction(
                eq("PLAYER_GAME_STAT"),
                eq(statId),
                eq("STAT_DELETED"),
                eq(8L),
                any(),
                contains("previous value 4"));
        verify(teamStatAggregationService).recalculate(gameId);
    }
}
