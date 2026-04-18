package com.dtached.auth.api.request;

import com.dtached.auth.application.facade.OAuthProvider;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Request body for {@code POST /api/auth/link-oauth}.
 *
 * <p>The authenticated user supplies a fresh provider token obtained
 * from the client-side OAuth popup. The backend verifies the token,
 * confirms the email matches, and writes the provider subject onto
 * the current user record.
 *
 * <p>{@code provider} defaults to {@code GOOGLE} for backward compatibility
 * with older frontends that do not send the field. For Apple, {@code idToken}
 * carries the authorization code.
 *
 * <p>See issue #408 / #574.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LinkOAuthRequest {

    @NotBlank(message = "idToken is required")
    private String idToken;

    /**
     * The OAuth provider to link. Defaults to {@code GOOGLE} when absent for
     * backward compat with older frontends. For Apple, {@code idToken} carries
     * the authorization code.
     *
     * <p>Jackson may call {@code setProvider(null)} when the field is absent;
     * {@link #getProvider()} guards against that and always returns a non-null value.
     */
    private OAuthProvider provider;

    /**
     * Optional first name — only delivered by Apple on the first authorization.
     * Mirrors the one-time name payload from Apple's identity response.
     */
    private String firstName;

    /**
     * Optional last name — only delivered by Apple on the first authorization.
     */
    private String lastName;

    /**
     * Returns the requested OAuth provider, defaulting to {@code GOOGLE} when the
     * field was absent from the request body. This preserves backward compatibility
     * with older frontends that omit the provider field.
     */
    public OAuthProvider getProvider() {
        return provider != null ? provider : OAuthProvider.GOOGLE;
    }
}
