package com.dtached.event.recap.api.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Partial update payload for an {@link com.dtached.event.recap.domain.entity.EventRecap}.
 * Null fields are left unchanged.
 */
@Data
public class UpdateRecapRequest {

    @Size(max = 200)
    private String title;

    private String bodyMarkdown;
}
