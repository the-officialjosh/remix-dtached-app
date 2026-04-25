package com.dtached.player.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

/**
 * Body for the reject / request-changes admin actions on the profile review
 * queue (issue #790). Reason is required and capped at 500 chars to match
 * the underlying column.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProfileReviewReasonRequest {

    @NotBlank(message = "Reason is required")
    @Size(max = 500, message = "Reason must be 500 characters or fewer")
    private String reason;
}
