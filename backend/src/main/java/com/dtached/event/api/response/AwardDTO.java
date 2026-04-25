package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Award row returned from the admin + public award endpoints (E.10 / #835).
 * Carries the hydrated display label/description from the {@code AwardType}
 * enum metadata so clients render without a second lookup.
 */
@Data
@Builder
public class AwardDTO {
    private Long id;
    private Long eventId;
    private Long divisionId;
    private Long gameId;
    private Long playerId;
    private String playerName;
    private Long teamId;
    private String teamName;
    private String awardType;
    private String awardTypeLabel;
    private String awardTypeDescription;
    private LocalDateTime awardedAt;
    private Long awardedByUserId;
    private String notes;
}
