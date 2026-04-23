package com.dtached.team.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

/**
 * Request body for {@code POST /api/staff/media}.
 *
 * <p>Replaces the legacy {@code Map<String, Object>} at the controller
 * boundary. The underlying {@code MediaService.createFromUrl} still
 * accepts a Map (documented as intentional in its javadoc per issue
 * #530); this DTO enforces types and validation at the controller.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UploadMediaRequest {

    @NotBlank(message = "url is required")
    private String url;

    @Pattern(regexp = "photo|video", message = "type must be 'photo' or 'video'")
    private String type;

    private Boolean isPremium;

    private String caption;

    private String album;

    private String tags;

    private Long playerId;

    private Long teamId;

    private Long eventId;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new HashMap<>();
        m.put("url", url);
        if (type != null) m.put("type", type);
        if (isPremium != null) m.put("isPremium", isPremium);
        if (caption != null) m.put("caption", caption);
        if (album != null) m.put("album", album);
        if (tags != null) m.put("tags", tags);
        if (playerId != null) m.put("playerId", playerId);
        if (teamId != null) m.put("teamId", teamId);
        if (eventId != null) m.put("eventId", eventId);
        return m;
    }
}
