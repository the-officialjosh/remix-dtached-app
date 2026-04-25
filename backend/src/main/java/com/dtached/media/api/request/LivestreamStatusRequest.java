package com.dtached.media.api.request;

import com.dtached.media.domain.entity.LivestreamStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Payload for {@code PUT /api/admin/livestreams/{id}/status} — transitions a
 * livestream to the given lifecycle state. See {@link LivestreamStatus}.
 */
@Data
public class LivestreamStatusRequest {

    @NotNull(message = "status is required")
    private LivestreamStatus status;
}
