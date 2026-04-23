package com.dtached.admin.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code PUT /api/admin/users/{userId}/role}.
 *
 * <p>Replaces the legacy {@code Map<String, String>} body. The {@code role}
 * field is required and must match one of the {@code UserRole} enum names.
 * Invalid role strings are rejected by Bean Validation before the service
 * executes, so the try/catch-IllegalArgumentException fallback in the old
 * handler is no longer needed.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChangeUserRoleRequest {

    @NotBlank(message = "role is required")
    @Pattern(
            regexp = "ADMIN|STAFF|COACH|TEAM_MANAGER|PLAYER",
            message = "role must be one of: ADMIN, STAFF, COACH, TEAM_MANAGER, PLAYER"
    )
    private String role;
}
