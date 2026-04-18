package com.dtached.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Typed request body for {@code POST /api/auth/refresh} (#355).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefreshTokenRequest {

    @NotBlank(message = "refreshToken is required")
    private String refreshToken;
}
