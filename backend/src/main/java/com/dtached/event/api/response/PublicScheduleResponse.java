package com.dtached.event.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Wire shape for {@code GET /api/public/events/{id}/schedule}. Carries the
 * event's games grouped by calendar date (ascending) → chronological order
 * within each day.
 *
 * <p>Vetted against
 * {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter#NEVER_PUBLIC_FIELDS}:
 * this response never emits a player row, so no masking call is required at
 * the service layer. Only team / field / division metadata and game scoreboard
 * fields are projected.
 *
 * <p>Issue #726 — Tournament v2 A.4.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PublicScheduleResponse {
    Long eventId;
    String eventName;
    List<ScheduleDay> days;

    /** One calendar day's bucket of games, sorted by {@code startTime ASC}. */
    @Value
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ScheduleDay {
        LocalDate date;
        List<PublicScheduleGame> games;
        /** Non-match agenda entries for the day (#968), ordered by start time. */
        List<PublicAgendaItem> agenda;
    }

    /** A non-match schedule entry (e.g. Registration, Media Day, a 1on1 competition). */
    @Value
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class PublicAgendaItem {
        Long id;
        LocalDateTime startTime;
        String label;
        String labelFr;
        String location;
    }

    /** Single game projection. Omits PII entirely (no player ids / names). */
    @Value
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class PublicScheduleGame {
        Long id;
        LocalDateTime startTime;
        String status;
        Integer homeScore;
        Integer awayScore;
        String roundLabel;
        Integer gameNumber;
        /**
         * Admin notes surfaced on the schedule (A.9 / #731). The UI truncates
         * to 50 chars on card views; the full string is available on the game
         * detail page for authenticated admins.
         */
        String notes;
        ScheduleTeamRef homeTeam;
        ScheduleTeamRef awayTeam;
        ScheduleFieldRef field;
        ScheduleDivisionRef division;
    }

    @Value
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ScheduleTeamRef {
        Long id;
        String name;
        String logo;
    }

    @Value
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ScheduleFieldRef {
        Long id;
        String name;
        String location;
        /**
         * A.8 follow-up (#918) — surface field number, current condition,
         * and weather snapshot on schedule cards. All fields are optional;
         * legacy free-form field rows omit them.
         */
        Integer fieldNumber;
        /** Persisted enum name: EXCELLENT | GOOD | FAIR | POOR. */
        String condition;
        Integer weatherTempCelsius;
        Integer weatherHumidityPct;
        /** ISO-8601 timestamp of the latest condition/weather write. */
        LocalDateTime lastConditionUpdateAt;
        ScheduleVenueRef venue;
    }

    /**
     * A.8 follow-up (#918) — venue summary projected from {@code Field.venue}.
     * Used by both the schedule card (capacity-light) and the game-detail
     * "Venue & Field" section (full amenities map).
     */
    @Value
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ScheduleVenueRef {
        Long id;
        String name;
        String location;
        Integer capacity;
        java.util.Map<String, Boolean> amenities;
    }

    @Value
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class ScheduleDivisionRef {
        Long id;
        String name;
    }
}
