package com.dtached.media.api.request;

import com.dtached.media.domain.entity.MediaTagEntityType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

/**
 * Payload for POST /api/admin/media/tags. See {@link MediaTagEntityType} for
 * the allowed polymorphic targets.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateMediaTagRequest {

    @NotNull(message = "mediaId is required")
    @Positive
    private Long mediaId;

    @NotNull(message = "entityType is required")
    private MediaTagEntityType entityType;

    @NotNull(message = "entityId is required")
    @Positive
    private Long entityId;
}
