package com.dtached.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Request body for {@code POST /api/auth/link-oauth}.
 *
 * <p>The authenticated user supplies a fresh Google ID token obtained
 * from the client-side Google OAuth popup. The backend verifies the
 * token, checks the email matches the current account, then persists
 * the Google subject and {@code GOOGLE} provider on the user record.
 *
 * <p>See issue #408.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LinkOAuthRequest {

    @NotBlank(message = "idToken is required")
    private String idToken;
}
