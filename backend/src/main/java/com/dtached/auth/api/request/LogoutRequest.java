package com.dtached.auth.api.request;

import lombok.*;

/**
 * Typed request body for {@code POST /api/auth/logout} (#355).
 *
 * <p>{@code refreshToken} is optional — the endpoint accepts an empty body to
 * support callers that only care about clearing the client-side session
 * (e.g. after an access-token expiry). When supplied, the facade revokes the
 * corresponding server-side refresh token.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LogoutRequest {

    private String refreshToken;
}
