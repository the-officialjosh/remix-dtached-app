package com.dtached.admin.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code PUT /api/admin/{playerId}/waiver-status}.
 *
 * <p>Replaces the legacy {@code Map<String, String>} body. The old handler
 * defaulted {@code status} to {@code "SIGNED"} on empty input — a footgun
 * that let an admin mass-sign waivers by accident. Status is now required
 * and restricted to the known enum strings.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OverrideWaiverStatusRequest {

    @NotBlank(message = "status is required")
    @Pattern(
            regexp = "PENDING|SENT|SIGNED|DECLINED|NOT_REQUIRED",
            message = "status must be one of: PENDING, SENT, SIGNED, DECLINED, NOT_REQUIRED"
    )
    private String status;
}
