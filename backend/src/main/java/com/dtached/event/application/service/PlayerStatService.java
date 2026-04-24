package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserEventScopeRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.request.RecordPlayerStatRequest;
import com.dtached.event.api.request.UpdatePlayerStatRequest;
import com.dtached.event.api.response.PlayerGameStatDTO;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.PlayerGameStat;
import com.dtached.event.domain.entity.StatDefinition;
import com.dtached.event.infrastructure.mapper.PlayerGameStatMapper;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.PlayerGameStatRepository;
import com.dtached.event.infrastructure.repository.StatDefinitionRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.shared.domain.enums.UserEventScopeType;
import com.dtached.shared.domain.enums.UserRole;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Records and queries player-attributed stat events for games. Writes require
 * the caller to be a global ADMIN / STAFF, or hold an active
 * {@link UserEventScopeType#SCORER} grant on the game's event.
 *
 * <p>Every mutation triggers
 * {@link TeamStatAggregationService#recalculate(Long)} inside the same
 * transaction so the persisted team rollup (E.3 / #752) is always consistent
 * with the live player_game_stat rows. Mutations that change values
 * (update / delete) also write a best-effort {@code audit_log} entry capturing
 * the previous value (E.6 / #770).
 *
 * <p>References issues #746 (E.2), #752 (E.3), #770 (E.6).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlayerStatService {

    static final String AUDIT_ENTITY = "PLAYER_GAME_STAT";

    private final PlayerGameStatRepository statRepository;
    private final GameRepository gameRepository;
    private final PlayerRepository playerRepository;
    private final StatDefinitionRepository statDefinitionRepository;
    private final UserRepository userRepository;
    private final UserEventScopeRepository scopeRepository;
    private final PlayerGameStatMapper mapper;
    private final TeamStatAggregationService teamStatAggregationService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<PlayerGameStatDTO> listByGame(Long gameId) {
        return mapper.toDTOList(statRepository.findByGameIdHydrated(gameId));
    }

    @Transactional
    public PlayerGameStatDTO record(Long gameId, RecordPlayerStatRequest request, String callerEmail) {
        Game game = gameRepository.findById(gameId)
                .orElseThrow(() -> new EntityNotFoundException("Game " + gameId + " not found"));

        User caller = requireUser(callerEmail);
        requireScorerOrStaff(caller, game);

        Player player = playerRepository.findById(request.getPlayerId())
                .orElseThrow(() -> new EntityNotFoundException("Player " + request.getPlayerId() + " not found"));
        StatDefinition def = statDefinitionRepository.findById(request.getStatDefinitionId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "StatDefinition " + request.getStatDefinitionId() + " not found"));

        PlayerGameStat saved = statRepository.save(PlayerGameStat.builder()
                .game(game)
                .player(player)
                .statDefinition(def)
                .value(request.getValue() == null ? 1 : request.getValue())
                .recordedBy(caller)
                .occurredAt(LocalDateTime.now())
                .notes(request.getNotes())
                .build());

        teamStatAggregationService.recalculate(gameId);

        return mapper.toDTO(statRepository.findByGameIdHydrated(gameId).stream()
                .filter(s -> s.getId().equals(saved.getId()))
                .findFirst()
                .orElse(saved));
    }

    /**
     * Stat correction — overwrites the value of an existing player_game_stat.
     * Captures the previous value in the audit_log via {@link AuditService}
     * (best-effort: audit failures cannot roll back the correction).
     *
     * <p>References issue #770 — Tournament v2 E.6.
     */
    @Transactional
    public PlayerGameStatDTO update(Long gameId, Long statId, UpdatePlayerStatRequest request, String callerEmail) {
        PlayerGameStat stat = statRepository.findById(statId)
                .orElseThrow(() -> new EntityNotFoundException("PlayerGameStat " + statId + " not found"));
        if (stat.getGame() == null || !stat.getGame().getId().equals(gameId)) {
            throw new EntityNotFoundException(
                    "PlayerGameStat " + statId + " is not associated with game " + gameId);
        }
        User caller = requireUser(callerEmail);
        requireScorerOrStaff(caller, stat.getGame());

        Integer previousValue = stat.getValue();
        stat.setValue(request.getValue());
        PlayerGameStat saved = statRepository.save(stat);

        Map<String, Object> previous = new LinkedHashMap<>();
        previous.put("value", previousValue);
        if (request.getReason() != null) {
            previous.put("reason", request.getReason());
        }
        auditService.logAction(
                AUDIT_ENTITY,
                saved.getId(),
                "STAT_UPDATED",
                caller.getId(),
                previous,
                "Stat value " + previousValue + " -> " + request.getValue()
                        + (request.getReason() == null ? "" : " (" + request.getReason() + ")"));

        teamStatAggregationService.recalculate(gameId);

        return mapper.toDTO(statRepository.findByGameIdHydrated(gameId).stream()
                .filter(s -> s.getId().equals(saved.getId()))
                .findFirst()
                .orElse(saved));
    }

    @Transactional
    public void softDelete(Long statId, String callerEmail) {
        PlayerGameStat stat = statRepository.findById(statId)
                .orElseThrow(() -> new EntityNotFoundException("PlayerGameStat " + statId + " not found"));
        User caller = requireUser(callerEmail);
        requireScorerOrStaff(caller, stat.getGame());
        Integer previousValue = stat.getValue();
        Long gameId = stat.getGame() == null ? null : stat.getGame().getId();
        stat.setDeletedAt(LocalDateTime.now());
        statRepository.save(stat);

        Map<String, Object> previous = new LinkedHashMap<>();
        previous.put("value", previousValue);
        auditService.logAction(
                AUDIT_ENTITY,
                stat.getId(),
                "STAT_DELETED",
                caller.getId(),
                previous,
                "Soft-deleted stat (previous value " + previousValue + ")");

        if (gameId != null) {
            teamStatAggregationService.recalculate(gameId);
        }
    }

    private User requireUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new AccessDeniedException("No matching user for " + email));
    }

    private void requireScorerOrStaff(User caller, Game game) {
        UserRole role = caller.getRole();
        if (role == UserRole.ADMIN || role == UserRole.STAFF) {
            return;
        }
        Long eventId = game.getEvent() == null ? null : game.getEvent().getId();
        if (eventId == null) {
            throw new AccessDeniedException("Game has no event scope; SCORER check impossible");
        }
        boolean hasScope = !scopeRepository
                .findByUserIdAndEventIdAndScopeAndRevokedAtIsNull(
                        caller.getId(), eventId, UserEventScopeType.SCORER)
                .isEmpty();
        if (!hasScope) {
            throw new AccessDeniedException(
                    "SCORER scope required on event " + eventId + " to record stats");
        }
    }
}
