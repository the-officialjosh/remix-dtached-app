package com.dtached.event.application.service;

import com.dtached.admin.api.request.BulkScheduleRequest;
import com.dtached.admin.api.request.ScheduleSlotInput;
import com.dtached.admin.api.response.BulkScheduleResponse;
import com.dtached.admin.api.response.BulkScheduleResponse.Action;
import com.dtached.admin.api.response.BulkScheduleResponse.SlotResult;
import com.dtached.admin.api.response.ScheduleConflictDTO;
import com.dtached.admin.infrastructure.mapper.ScheduleConflictMapper;
import com.dtached.event.application.service.ScheduleConflictService.ScheduleConflict;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.infrastructure.mapper.GameMapper;
import com.dtached.event.infrastructure.repository.EventDivisionRepository;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.FieldRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Event-domain write service for admin bulk-schedule operations.
 *
 * <p>This service lives inside {@code event.application.service} — alongside
 * the repositories it uses — because the Event ACL forbids
 * {@code admin.application.service..} from importing
 * {@code event.infrastructure.repository..}. The admin-facing
 * {@code AdminScheduleService} delegates every call here.
 *
 * <p>Creates or updates {@link Game} rows directly via {@link GameRepository};
 * the existing {@code AdminGameService.createOrUpdateGame} stores the field as
 * a free-text string and does not resolve {@code fieldEntity} / {@code event}
 * / {@code division} FKs, so the schedule path cannot simply delegate there.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduleAdminWriteService {

    private final GameRepository gameRepository;
    private final TeamRepository teamRepository;
    private final FieldRepository fieldRepository;
    private final EventRepository eventRepository;
    private final EventDivisionRepository divisionRepository;
    private final GameMapper gameMapper;
    private final ScheduleConflictService scheduleConflictService;
    private final ScheduleConflictMapper scheduleConflictMapper;

    @Transactional(readOnly = true)
    public List<ScheduleConflictDTO> getConflictsForEvent(Long eventId) {
        return scheduleConflictMapper.toDTOList(scheduleConflictService.findConflictsForEvent(eventId));
    }

    @Transactional
    public BulkScheduleResponse bulkSchedule(BulkScheduleRequest request) {
        Long eventId = request.getEventId();
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Event not found: " + eventId));

        int defaultDuration = request.getDefaultDurationMinutes() != null && request.getDefaultDurationMinutes() > 0
                ? request.getDefaultDurationMinutes()
                : ScheduleConflictService.DEFAULT_GAME_DURATION_MINUTES;

        List<Game> created = new ArrayList<>();
        List<Game> updated = new ArrayList<>();
        List<ScheduleSlotInput> slots = request.getGames();
        List<SlotResult> results = new ArrayList<>(slots.size());

        for (int idx = 0; idx < slots.size(); idx++) {
            ScheduleSlotInput slot = slots.get(idx);
            LocalDateTime start = parseStartTime(slot.getStartTime());
            Field field = fieldRepository.findById(slot.getFieldId())
                    .orElseThrow(() -> new IllegalArgumentException("Field not found: " + slot.getFieldId()));

            boolean isNew = slot.getGameId() == null;
            Game game = isNew
                    ? new Game()
                    : gameRepository.findById(slot.getGameId())
                        .orElseThrow(() -> new IllegalArgumentException("Game not found: " + slot.getGameId()));

            game.setEvent(event);
            game.setFieldEntity(field);
            if (field.getName() != null) game.setField(field.getName());
            game.setStartTime(start);
            game.setHomeTeam(teamRepository.findById(slot.getHomeTeamId())
                    .orElseThrow(() -> new IllegalArgumentException("Home team not found: " + slot.getHomeTeamId())));
            game.setAwayTeam(teamRepository.findById(slot.getAwayTeamId())
                    .orElseThrow(() -> new IllegalArgumentException("Away team not found: " + slot.getAwayTeamId())));

            if (slot.getDivisionId() != null) {
                EventDivision division = divisionRepository.findById(slot.getDivisionId())
                        .orElseThrow(() -> new IllegalArgumentException("Division not found: " + slot.getDivisionId()));
                game.setDivision(division);
            }
            if (slot.getType() != null && !slot.getType().isBlank()) {
                game.setType(slot.getType());
            } else if (isNew && (game.getType() == null || game.getType().isBlank())) {
                game.setType("7v7");
            }
            if (isNew && (game.getStatus() == null || game.getStatus().isBlank())) {
                // Canonical GameStatus.SCHEDULED — V118 CHECK constraint rejects
                // the legacy lowercase form.
                game.setStatus(com.dtached.event.domain.enums.GameStatus.SCHEDULED.name());
            }
            game.setLastUpdatedAt(LocalDateTime.now());

            Game saved = gameRepository.save(game);
            if (isNew) created.add(saved); else updated.add(saved);
            results.add(SlotResult.builder()
                    .slotIndex(idx)
                    .gameId(saved.getId())
                    .action(isNew ? Action.CREATED : Action.UPDATED)
                    .build());
            log.debug("Bulk schedule {} game id={} field={} start={}",
                    isNew ? "created" : "updated",
                    saved.getId(),
                    saved.getFieldEntity() != null ? saved.getFieldEntity().getId() : null,
                    saved.getStartTime());
            if (slot.getDurationMinutes() != null && slot.getDurationMinutes() > 0) {
                log.trace("Row duration override {} min (default {})", slot.getDurationMinutes(), defaultDuration);
            }
        }

        // Post-write conflict scan across the whole event, filtered down to
        // conflicts that touch one of the rows we just persisted.
        List<ScheduleConflict> all = scheduleConflictService.findConflictsForEvent(eventId);
        Set<Long> touched = new HashSet<>();
        created.forEach(g -> touched.add(g.getId()));
        updated.forEach(g -> touched.add(g.getId()));
        List<ScheduleConflict> relevant = all.stream()
                .filter(c -> touched.contains(c.gameAId()) || touched.contains(c.gameBId()))
                .toList();

        return BulkScheduleResponse.builder()
                .created(gameMapper.toDTOList(created))
                .updated(gameMapper.toDTOList(updated))
                .results(results)
                .conflicts(scheduleConflictMapper.toDTOList(relevant))
                .build();
    }

    private static LocalDateTime parseStartTime(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("startTime is required");
        }
        try {
            return LocalDateTime.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Invalid startTime: " + raw);
        }
    }
}
