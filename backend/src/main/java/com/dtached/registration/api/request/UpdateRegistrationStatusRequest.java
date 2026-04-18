package com.dtached.registration.api.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Payload for an admin status transition on any registration (team or individual).
 * The {@code status} must match one of the legal values documented in
 * {@link com.dtached.registration.application.service.RegistrationService}.
 */
@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class UpdateRegistrationStatusRequest {

    @NotBlank(message = "Status is required")
    private String status;
}
