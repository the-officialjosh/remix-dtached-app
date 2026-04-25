package com.dtached.media.api.request;

import com.dtached.media.domain.entity.HighlightLabel;
import lombok.Data;

@Data
public class PlayerHighlightUpdateRequest {
    private HighlightLabel label;
    private Boolean isFeatured;
    private Integer orderIndex;
}
