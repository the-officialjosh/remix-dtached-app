package com.dtached.media.api.response;

import lombok.*;

@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class MediaDTO {
    private Long id;
    private Long playerId;
    private Long teamId;
    private String url;
    private String type;
    private Boolean isPremium;
    private Long eventId;
    private String eventName;
    private String caption;
    private String album;
    private String tags;
    private String uploadedAt;
    /** Serialised as the enum name (DRAFT | PUBLIC | UNLISTED). */
    private String visibility;
    /** ISO-8601 timestamp; null until the media is published. */
    private String publishedAt;
}
