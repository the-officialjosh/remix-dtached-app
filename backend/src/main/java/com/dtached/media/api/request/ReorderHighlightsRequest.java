package com.dtached.media.api.request;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class ReorderHighlightsRequest {
    @NotEmpty
    private List<Long> highlightIds;
}
