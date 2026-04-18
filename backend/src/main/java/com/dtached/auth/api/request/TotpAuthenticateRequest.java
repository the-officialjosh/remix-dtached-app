package com.dtached.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Request body for {@code POST /api/auth/2fa/authenticate}.
 *
 * <p>Replaces the legacy {@code Map<String, String>} body that took
 * {@code email + code}. The facade now uses a short-lived
 * pending-auth token (purpose claim strictly validated) as the principal
 * carrier, which makes the email field unnecessary and closes an
 * enumeration vector on the step-up endpoint.
 */
@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class TotpAuthenticateRequest {

    @NotBlank(message = "pendingAuthToken is required")
    private String pendingAuthToken;

    @NotBlank(message = "code is required")
    @Size(min = 6, max = 6, message = "code must be exactly 6 digits")
    private String code;
}
