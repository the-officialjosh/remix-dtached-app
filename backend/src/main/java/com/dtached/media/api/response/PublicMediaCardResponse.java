package com.dtached.media.api.response;

import lombok.Builder;
import lombok.Value;

/**
 * Lean per-item payload for public media gallery endpoints (G.4).
 * Deliberately narrow: no uploader, no tags column, no internal flags —
 * routes through {@link com.dtached.shared.api.dto.publicapi.PublicDtoFilter}.
 */
@Value
@Builder
public class PublicMediaCardResponse {
    Long id;
    String url;
    String type;
    String album;
    String caption;
    String publishedAt;
}
