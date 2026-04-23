package com.dtached.team.api.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

/**
 * Request body for {@code PUT /api/staff/games/{id}/livestream}.
 *
 * <p>Replaces the legacy {@code Map<String, Object>} at the controller
 * boundary. All fields are optional — the service applies a partial
 * update only to fields that are present. Types are now enforced at
 * JSON binding; the service still accepts a Map (documented as
 * intentional in its javadoc per issue #530) and the controller
 * translates this DTO into that Map shape.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateLivestreamRequest {

    private String streamUrl;
    private String status;
    private Integer homeScore;
    private Integer awayScore;
    private Long possessionTeamId;
    private Integer currentDown;
    private String distance;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new HashMap<>();
        if (streamUrl != null) m.put("streamUrl", streamUrl);
        if (status != null) m.put("status", status);
        if (homeScore != null) m.put("homeScore", homeScore);
        if (awayScore != null) m.put("awayScore", awayScore);
        if (possessionTeamId != null) m.put("possessionTeamId", possessionTeamId);
        if (currentDown != null) m.put("currentDown", currentDown);
        if (distance != null) m.put("distance", distance);
        return m;
    }
}
