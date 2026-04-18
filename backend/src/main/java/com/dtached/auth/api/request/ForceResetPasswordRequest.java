package com.dtached.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Typed request body for {@code POST /api/auth/force-reset-password} (#355).
 *
 * <p>Used when an authenticated user is forced to reset their password
 * (e.g. expired compliance policy). The current password is not required —
 * the endpoint relies on the caller already being authenticated.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ForceResetPasswordRequest {

    @NotBlank(message = "newPassword is required")
    @Size(min = 8, message = "newPassword must be at least 8 characters")
    private String newPassword;
}
