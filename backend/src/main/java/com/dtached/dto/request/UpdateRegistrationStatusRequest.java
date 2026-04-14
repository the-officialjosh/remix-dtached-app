package com.dtached.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Payload for an admin status transition on any registration (team or individual).
 * The {@code status} must match one of the legal values documented in
 * {@link com.dtached.service.registration.RegistrationService}.
 */
@Data
@NoArgsConstructor @AllArgsConstructor
@Builder
public class UpdateRegistrationStatusRequest {

    @NotBlank(message = "Status is required")
    private String status;
}
