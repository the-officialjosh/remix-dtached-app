package com.dtached.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for {@code POST /api/auth/2fa/verify}.
 *
 * <p>Replaces the legacy {@code Map<String, String>} body taking a bare
 * {@code code} field. Bean-Validation rejects payloads before the controller
 * runs, so the length/format branch that used to live in the handler is now
 * a 400 contract guaranteed by {@code @Valid}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TotpVerifyRequest {

    @NotBlank(message = "code is required")
    @Size(min = 6, max = 6, message = "code must be exactly 6 digits")
    @Pattern(regexp = "\\d{6}", message = "code must be 6 numeric digits")
    private String code;
}
