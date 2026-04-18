package com.dtached.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Typed request body for {@code POST /api/auth/passkey/register/finish}.
 *
 * <p>{@code responseJson} is the full {@link com.yubico.webauthn.data.PublicKeyCredential}
 * payload from {@code navigator.credentials.create()}, JSON-serialized — NOT an
 * ad-hoc shape, this is the standard WebAuthn wire format so Yubico can verify
 * it directly. Clients must send it as a JSON string literal; nested-object
 * shapes are no longer supported (CLAUDE.md DTO discipline / #360).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebAuthnFinishRegistrationRequest {

    @NotBlank(message = "responseJson is required")
    private String responseJson;

    @Size(max = 120, message = "displayName must be at most 120 characters")
    private String displayName;
}
