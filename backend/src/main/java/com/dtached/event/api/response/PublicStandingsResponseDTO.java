package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * Top-level payload for {@code GET /api/public/standings}. Groups standings
 * rows by division for a single event. Issue #748 — Tournament v2 B.5.
 *
 * <p>{@code updatedAt} is the most recent {@code updatedAt} across the
 * event's standings rows; {@code null} when the event has no standings yet.
 */
@Data
@Builder
public class PublicStandingsResponseDTO {
    private Long eventId;
    private String eventName;
    private String updatedAt;
    private List<DivisionStandingsDTO> divisions;
}
