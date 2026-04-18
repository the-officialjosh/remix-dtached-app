package com.dtached.auth.api.request;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OAuthRequest {
    /**
     * The OAuth credential token supplied by the client.
     *
     * <p>For Google, this is a standard OIDC id_token (JWT).
     *
     * <p>For Apple, this field carries the authorization code (not an id_token).
     * See {@code AppleOAuthTokenVerifier} for why.
     */
    private String idToken;

    /**
     * Optional. Apple delivers one-time name payload only on FIRST sign-in.
     */
    private String firstName;  // Apple sends name only on first auth

    private String lastName;
}
