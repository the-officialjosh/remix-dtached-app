package com.dtached.event.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.event.api.request.CreateAwardRequest;
import com.dtached.event.api.response.AwardDTO;
import com.dtached.event.api.response.AwardTypeDTO;
import com.dtached.event.domain.entity.Award;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.enums.AwardType;
import com.dtached.event.domain.enums.StatSportFormat;
import com.dtached.event.infrastructure.repository.AwardRepository;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Award create / list / revoke operations for tournament staff. Mutations
 * are wrapped in audit_log writes via {@link AuditService} (best-effort —
 * audit failures cannot roll back the mutation transaction).
 *
 * <p>Reads return {@link AwardDTO}s with display label + description hydrated
 * from {@link AwardType} metadata so callers don't repeat the lookup.
 *
 * <p>References issues #835 (E.10), #851 (E.11), #862 (E.12).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AwardService {

    static final String AUDIT_ENTITY = "AWARD";

    private final AwardRepository awardRepository;
    private final EventRepository eventRepository;
    private final EventDivisionRepository divisionRepository;
    private final GameRepository gameRepository;
    private final PlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<AwardDTO> listByEvent(Long eventId) {
        return awardRepository.findByEventIdHydrated(eventId).stream().map(AwardService::toDTO).toList();
    }

    @Transactional(readOnly = true)
    public List<AwardDTO> listByPlayer(Long playerId) {
        return awardRepository.findByPlayerIdHydrated(playerId).stream().map(AwardService::toDTO).toList();
    }

    @Transactional
    public AwardDTO create(Long eventId, CreateAwardRequest request, String callerEmail) {
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new EntityNotFoundException("Event " + eventId + " not found"));
        Player player = playerRepository.findById(request.getPlayerId())
                .orElseThrow(() -> new EntityNotFoundException("Player " + request.getPlayerId() + " not found"));
        User caller = userRepository.findByEmail(callerEmail)
                .orElseThrow(() -> new AccessDeniedException("No matching user for " + callerEmail));

        AwardType type = request.getAwardType();
        if (type.requiresGame() && request.getGameId() == null) {
            throw new IllegalArgumentException(
                    "awardType " + type + " requires a gameId");
        }

        StatSportFormat format = parseEventFormat(event.getFormat());
        if (format != null && !type.isSupportedFor(format)) {
            throw new IllegalArgumentException(
                    "awardType " + type + " is not supported for sport format " + format);
        }

        Game game = null;
        if (request.getGameId() != null) {
            game = gameRepository.findById(request.getGameId())
                    .orElseThrow(() -> new EntityNotFoundException("Game " + request.getGameId() + " not found"));
        }
        EventDivision division = null;
        if (request.getDivisionId() != null) {
            division = divisionRepository.findById(request.getDivisionId())
                    .orElseThrow(() -> new EntityNotFoundException("Division " + request.getDivisionId() + " not found"));
        }

        Award entity = Award.builder()
                .event(event)
                .player(player)
                .team(player.getTeam())
                .division(division)
                .game(game)
                .awardType(type)
                .awardedBy(caller)
                .awardedAt(LocalDateTime.now())
                .notes(request.getNotes())
                .build();

        Award saved;
        try {
            saved = awardRepository.save(entity);
            awardRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException(
                    "Player " + player.getId() + " already holds award " + type
                            + " for event " + eventId, ex);
        }

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("awardType", type.name());
        snapshot.put("playerId", player.getId());
        snapshot.put("gameId", request.getGameId());
        auditService.logAction(
                AUDIT_ENTITY, saved.getId(), "AWARD_CREATED",
                caller.getId(), snapshot,
                "Awarded " + type + " to player " + player.getId() + " at event " + eventId);

        return toDTO(saved);
    }

    @Transactional
    public void revoke(Long eventId, Long awardId, String callerEmail) {
        Award award = awardRepository.findById(awardId)
                .orElseThrow(() -> new EntityNotFoundException("Award " + awardId + " not found"));
        if (award.getEvent() == null || !award.getEvent().getId().equals(eventId)) {
            throw new EntityNotFoundException(
                    "Award " + awardId + " is not associated with event " + eventId);
        }
        User caller = userRepository.findByEmail(callerEmail)
                .orElseThrow(() -> new AccessDeniedException("No matching user for " + callerEmail));

        award.setDeletedAt(LocalDateTime.now());
        awardRepository.save(award);

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("awardType", award.getAwardType() == null ? null : award.getAwardType().name());
        snapshot.put("playerId", award.getPlayer() == null ? null : award.getPlayer().getId());
        auditService.logAction(
                AUDIT_ENTITY, award.getId(), "AWARD_REVOKED",
                caller.getId(), snapshot,
                "Revoked award " + awardId + " at event " + eventId);
    }

    public List<AwardTypeDTO> listAwardTypes() {
        return Arrays.stream(AwardType.values())
                .map(t -> AwardTypeDTO.builder()
                        .type(t.name())
                        .label(t.getLabel())
                        .description(t.getDescription())
                        .requiresGame(t.requiresGame())
                        .supportedFormats(Arrays.stream(StatSportFormat.values())
                                .filter(t::isSupportedFor)
                                .map(Enum::name)
                                .toList())
                        .build())
                .toList();
    }

    /**
     * Best-effort mapping from the free-form {@code TournamentEvent.format}
     * string to the {@link StatSportFormat} enum. Returns null when the event
     * has no recognised format (skips compatibility check).
     */
    static StatSportFormat parseEventFormat(String raw) {
        if (raw == null) return null;
        String normalised = raw.trim().toLowerCase();
        return switch (normalised) {
            case "7v7", "7-v-7", "seven_v_seven" -> StatSportFormat.SEVEN_V_SEVEN;
            case "5v5", "5v5_girls_flag", "girls_flag", "five_v_five_girls_flag"
                    -> StatSportFormat.FIVE_V_FIVE_GIRLS_FLAG;
            default -> null;
        };
    }

    static AwardDTO toDTO(Award a) {
        AwardType type = a.getAwardType();
        return AwardDTO.builder()
                .id(a.getId())
                .eventId(a.getEvent() == null ? null : a.getEvent().getId())
                .divisionId(a.getDivision() == null ? null : a.getDivision().getId())
                .gameId(a.getGame() == null ? null : a.getGame().getId())
                .playerId(a.getPlayer() == null ? null : a.getPlayer().getId())
                .playerName(a.getPlayer() == null ? null
                        : (safe(a.getPlayer().getFirstName()) + " " + safe(a.getPlayer().getLastName())).trim())
                .teamId(a.getTeam() == null ? null : a.getTeam().getId())
                .teamName(a.getTeam() == null ? null : a.getTeam().getName())
                .awardType(type == null ? null : type.name())
                .awardTypeLabel(type == null ? null : type.getLabel())
                .awardTypeDescription(type == null ? null : type.getDescription())
                .awardedAt(a.getAwardedAt())
                .awardedByUserId(a.getAwardedBy() == null ? null : a.getAwardedBy().getId())
                .notes(a.getNotes())
                .build();
    }

    private static String safe(String s) { return s == null ? "" : s; }
}
