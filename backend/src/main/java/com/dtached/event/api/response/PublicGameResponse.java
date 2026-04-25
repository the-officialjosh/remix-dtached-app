package com.dtached.event.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Wire shape for {@code GET /api/public/games/{id}}. Intentionally narrower
 * than {@link GameDTO}: only fields that scoreboard/leaderboard clients need,
 * nothing that touches a player row. Vetted against
 * {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter#NEVER_PUBLIC_FIELDS}.
 *
 * <p>{@code lastUpdatedAt} is the freshness signal that drives both the SSE
 * subscription (C.14) and polling fallbacks — clients compare it against
 * their last-seen timestamp to decide whether to re-render.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PublicGameResponse {
    Long id;
    String homeTeam;
    String awayTeam;
    Long homeTeamId;
    Long awayTeamId;
    /** Free-form / legacy field name on {@code game.field}. */
    String field;
    /**
     * A.8 follow-up (#918) — structured venue/field summary projected from
     * {@code Field.venue}. Null when the game still uses the legacy free-form
     * {@link #field} string or when the field is not linked to a venue.
     */
    com.dtached.event.api.response.PublicScheduleResponse.ScheduleFieldRef fieldDetail;
    String type;
    LocalDateTime startTime;
    String status;
    Integer homeScore;
    Integer awayScore;
    Long possessionTeamId;
    Integer currentDown;
    String distance;
    String yardLine;
    Integer period;
    /**
     * Division-level period format (plan C.5 / #754). {@code TWO_HALVES} or
     * {@code FOUR_QUARTERS}. Lets the scoreboard render "Halftime" vs "Q3"
     * without a second division lookup.
     */
    String periodFormat;
    /** Max periods for this game's format — 2 for halves, 4 for quarters. */
    Integer maxPeriods;
    /** Configured per-period duration in seconds (RESET target). */
    Integer periodDurationSeconds;
    Integer clockSeconds;
    Boolean isClockRunning;
    LocalDateTime lastScoredAt;
    LocalDateTime lastUpdatedAt;
    /**
     * Append-only status transitions for this game, newest first. Populated
     * by the detail endpoint (A.7 / #729); nullable so that list/streaming
     * responses that only need the scoreboard slice keep the wire format
     * unchanged.
     */
    List<PublicGameStatusHistoryEntry> statusHistory;
}
