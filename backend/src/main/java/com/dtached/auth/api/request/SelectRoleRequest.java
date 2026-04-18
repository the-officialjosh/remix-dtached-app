package com.dtached.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Typed request body for {@code POST /api/auth/select-role} (#355).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SelectRoleRequest {

    @NotBlank(message = "role is required")
    private String role;
}
