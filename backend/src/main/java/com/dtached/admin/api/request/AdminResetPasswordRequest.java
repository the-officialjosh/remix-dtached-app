package com.dtached.admin.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code PUT /api/admin/users/{userId}/reset-password}.
 *
 * <p>Replaces the legacy {@code Map<String, String>} body. The service
 * imposes its own password-strength check (throws
 * IllegalArgumentException); this DTO enforces only the coarse
 * length/presence guard at the controller boundary.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminResetPasswordRequest {

    @NotBlank(message = "tempPassword is required")
    @Size(min = 8, max = 128, message = "tempPassword must be 8-128 characters")
    private String tempPassword;
}
