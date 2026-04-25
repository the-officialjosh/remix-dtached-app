package com.dtached.event.api.response;

import lombok.Builder;
import lombok.Data;

/**
 * Single entry on the public {@code /api/public/events/{id}/leaders} response
 * (E.4 / #758). One row per ranked subject (team or player).
 */
@Data
@Builder
public class LeaderboardEntryDTO {
    private int rank;
    /** PLAYER or TEAM — mirrors the request {@code type}. */
    private String type;
    /** Numeric id of the player or team this entry refers to. */
    private Long subjectId;
    /** Display name (player full name or team name). */
    private String name;
    /** Aggregated stat value for the subject. */
    private long value;
    /** Player photo / team logo URL when available; nullable. */
    private String imageUrl;
}
