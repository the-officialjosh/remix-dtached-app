package com.dtached.media.api.response;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class PlayerHighlightResponse {
    Long id;
    Long playerId;
    Long mediaId;
    String mediaUrl;
    String label;
    boolean isFeatured;
    int orderIndex;
}
