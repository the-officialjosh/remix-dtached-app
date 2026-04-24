package com.dtached.event.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserEventScopeRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.request.RecordPlayerStatRequest;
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
import java.util.List;

/**
 * Records and queries player-attributed stat events for games. Writes require
 * the caller to be a global ADMIN / STAFF, or hold an active
 * {@link UserEventScopeType#SCORER} grant on the game's event.
 *
 * <p>Every mutation triggers
 * {@link TeamStatAggregationService#recalculate(Long)} inside the same
 * transaction so the persisted team rollup (E.3 / #752) is always consistent
 * with the live player_game_stat rows.
 *
 * <p>References issues #746 (E.2), #752 (E.3).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlayerStatService {

    private final PlayerGameStatRepository statRepository;
    private final GameRepository gameRepository;
    private final PlayerRepository playerRepository;
    private final StatDefinitionRepository statDefinitionRepository;
    private final UserRepository userRepository;
    private final UserEventScopeRepository scopeRepository;
    private final PlayerGameStatMapper mapper;
    private final TeamStatAggregationService teamStatAggregationService;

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

    @Transactional
    public void softDelete(Long statId, String callerEmail) {
        PlayerGameStat stat = statRepository.findById(statId)
                .orElseThrow(() -> new EntityNotFoundException("PlayerGameStat " + statId + " not found"));
        User caller = requireUser(callerEmail);
        requireScorerOrStaff(caller, stat.getGame());
        Long gameId = stat.getGame() == null ? null : stat.getGame().getId();
        stat.setDeletedAt(LocalDateTime.now());
        statRepository.save(stat);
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
