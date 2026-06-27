package com.dtached.event.application.service;

import com.dtached.event.api.response.PublicScheduleResponse;
import com.dtached.event.api.response.PublicScheduleResponse.PublicScheduleGame;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleDay;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleDivisionRef;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleFieldRef;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleTeamRef;
import com.dtached.event.api.response.PublicScheduleResponse.ScheduleVenueRef;
import com.dtached.event.api.response.PublicScheduleResponse.PublicAgendaItem;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.event.domain.entity.EventScheduleItem;
import com.dtached.event.domain.entity.Field;
import com.dtached.event.domain.entity.FieldCondition;
import com.dtached.event.domain.entity.Game;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.entity.Venue;
import com.dtached.event.infrastructure.repository.EventRepository;
import com.dtached.event.infrastructure.repository.GameRepository;
import com.dtached.event.infrastructure.repository.EventScheduleItemRepository;
import com.dtached.team.domain.entity.Team;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Read-only public schedule projection: groups an event's games by calendar
 * date and projects each row to a {@link PublicScheduleResponse.PublicScheduleGame}
 * with just the team / field / division metadata a public scoreboard needs.
 *
 * <p>Filtering rules (documented so the shape is stable across the frontend
 * and admin tooling):
 * <ul>
 *   <li>Games with a {@code null startTime} are dropped — we cannot bucket
 *       them by day.</li>
 *   <li>Games whose status is {@code CANCELLED} or {@code POSTPONED}
 *       (case-insensitive) are dropped — the public schedule only shows
 *       scheduled / in-progress / completed fixtures.</li>
 *   <li>Soft-deleted rows are excluded transparently by the
 *       {@code @SQLRestriction("deleted_at IS NULL")} on {@link Game}.</li>
 * </ul>
 *
 * <p>Vetted against
 * {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter}: no player row
 * is emitted, so no masking call is required.
 *
 * <p>Issue #726 — Tournament v2 A.4.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PublicScheduleService {

    private static final Set<String> HIDDEN_STATUSES = Set.of("CANCELLED", "POSTPONED");

    private final EventRepository eventRepository;
    private final GameRepository gameRepository;
    private final EventScheduleItemRepository scheduleItemRepository;

    @Transactional(readOnly = true)
    public PublicScheduleResponse getSchedule(Long eventId) {
        if (eventId == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "event_not_found");
        }
        TournamentEvent event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "event_not_found"));

        // Group surviving games by start-date (LocalDate).
        Map<LocalDate, List<PublicScheduleGame>> gamesByDay = new LinkedHashMap<>();
        gameRepository.findByEventId(eventId).stream()
                .filter(g -> g.getStartTime() != null)
                .filter(g -> !isHidden(g.getStatus()))
                .sorted(Comparator.comparing(Game::getStartTime))
                .forEach(g -> gamesByDay
                        .computeIfAbsent(g.getStartTime().toLocalDate(), k -> new ArrayList<>())
                        .add(projectGame(g)));

        // Non-match agenda items (#968), grouped by day; the query already orders them.
        Map<LocalDate, List<PublicAgendaItem>> agendaByDay = new LinkedHashMap<>();
        scheduleItemRepository.findByEventIdOrderByStartTimeAscSortOrderAsc(eventId).stream()
                .filter(a -> a.getStartTime() != null)
                .forEach(a -> agendaByDay
                        .computeIfAbsent(a.getStartTime().toLocalDate(), k -> new ArrayList<>())
                        .add(projectAgenda(a)));

        // Union of every day that has games and/or agenda, ascending.
        Set<LocalDate> allDays = new TreeSet<>();
        allDays.addAll(gamesByDay.keySet());
        allDays.addAll(agendaByDay.keySet());

        List<ScheduleDay> days = allDays.stream()
                .map(d -> ScheduleDay.builder()
                        .date(d)
                        .games(gamesByDay.getOrDefault(d, List.of()))
                        .agenda(agendaByDay.get(d))
                        .build())
                .toList();

        return PublicScheduleResponse.builder()
                .eventId(event.getId())
                .eventName(event.getName())
                .days(days)
                .build();
    }

    private boolean isHidden(String status) {
        if (status == null) return false;
        return HIDDEN_STATUSES.contains(status.toUpperCase(Locale.ROOT));
    }

    private PublicScheduleGame projectGame(Game g) {
        return PublicScheduleGame.builder()
                .id(g.getId())
                .startTime(g.getStartTime())
                .status(g.getStatus())
                .homeScore(g.getHomeScore())
                .awayScore(g.getAwayScore())
                .roundLabel(g.getRoundLabel())
                .gameNumber(g.getGameNumber())
                .notes(g.getNotes())
                .homeTeam(projectTeam(g.getHomeTeam()))
                .awayTeam(projectTeam(g.getAwayTeam()))
                .field(projectField(g.getFieldEntity(), g.getField()))
                .division(projectDivision(g.getDivision()))
                .build();
    }

    private ScheduleTeamRef projectTeam(Team team) {
        if (team == null) return null;
        return ScheduleTeamRef.builder()
                .id(team.getId())
                .name(team.getName())
                .logo(team.getLogoUrl())
                .build();
    }

    private ScheduleFieldRef projectField(Field field, String freeformFieldName) {
        if (field != null) {
            FieldCondition condition = field.getFieldCondition();
            return ScheduleFieldRef.builder()
                    .id(field.getId())
                    .name(field.getName())
                    .location(field.getLocation())
                    .fieldNumber(field.getFieldNumber())
                    .condition(condition != null ? condition.name() : null)
                    .weatherTempCelsius(field.getWeatherTempCelsius())
                    .weatherHumidityPct(field.getWeatherHumidityPct())
                    .lastConditionUpdateAt(field.getLastConditionUpdateAt())
                    .venue(projectVenue(field.getVenue()))
                    .build();
        }
        if (freeformFieldName != null && !freeformFieldName.isBlank()) {
            return ScheduleFieldRef.builder()
                    .name(freeformFieldName)
                    .build();
        }
        return null;
    }

    /**
     * A.8 follow-up (#918) — project the {@link Venue} parent of a field
     * onto the wire summary. Returns {@code null} when the field is legacy
     * event-scoped (no venue link).
     */
    private ScheduleVenueRef projectVenue(Venue venue) {
        if (venue == null) return null;
        return ScheduleVenueRef.builder()
                .id(venue.getId())
                .name(venue.getName())
                .location(venue.getLocation())
                .capacity(venue.getCapacity())
                .amenities(venue.getAmenities())
                .build();
    }

    private ScheduleDivisionRef projectDivision(EventDivision division) {
        if (division == null) return null;
        return ScheduleDivisionRef.builder()
                .id(division.getId())
                .name(division.getName())
                .build();
    }

    private PublicAgendaItem projectAgenda(EventScheduleItem a) {
        return PublicAgendaItem.builder()
                .id(a.getId())
                .startTime(a.getStartTime())
                .label(a.getLabel())
                .labelFr(a.getLabelFr())
                .location(a.getLocation())
                .build();
    }
}
