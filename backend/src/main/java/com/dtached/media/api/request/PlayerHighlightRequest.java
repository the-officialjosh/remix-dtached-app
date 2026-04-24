package com.dtached.media.api.request;

import com.dtached.media.domain.entity.HighlightLabel;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class PlayerHighlightRequest {

    @NotNull
    private Long mediaId;

    private HighlightLabel label;

    private Boolean isFeatured;

    private Integer orderIndex;
}
