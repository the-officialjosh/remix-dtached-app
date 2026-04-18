package com.dtached.auth.api.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Typed request body for {@code POST /api/auth/forgot-password} (#355).
 *
 * <p>The service deliberately returns a uniform success message regardless of
 * whether the email matches a real account (anti-enumeration); Jakarta
 * validation catches syntactic issues as 400 before reaching that path.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ForgotPasswordRequest {

    @NotBlank(message = "email is required")
    @Email(message = "email must be a valid address")
    private String email;
}
