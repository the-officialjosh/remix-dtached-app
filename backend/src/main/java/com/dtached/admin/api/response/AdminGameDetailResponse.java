package com.dtached.admin.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Admin-only read model for {@code GET /api/admin/games/{id}}. Strict
 * superset of
 * {@link com.dtached.event.api.response.PublicGameResponse}: adds fields
 * that must not leak to the public scoreboard — admin {@code notes},
 * forfeit flags, and an enriched status timeline carrying the {@code
 * changedByUserId}. A.7 / #729.
 */
@Value
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AdminGameDetailResponse {
    Long id;
    String homeTeam;
    String awayTeam;
    Long homeTeamId;
    Long awayTeamId;
    String field;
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
    Integer clockSeconds;
    LocalDateTime lastScoredAt;
    LocalDateTime lastUpdatedAt;
    String roundLabel;
    Integer gameNumber;
    Long divisionId;
    String divisionName;

    // ─── Admin-only fields ───
    String notes;
    Boolean isForfeit;
    Long forfeitTeamId;

    List<AdminGameStatusHistoryEntry> statusHistory;
}
