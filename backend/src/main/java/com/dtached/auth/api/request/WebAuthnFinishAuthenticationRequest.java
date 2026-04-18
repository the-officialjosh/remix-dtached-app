package com.dtached.auth.api.request;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

/**
 * Typed request body for {@code POST /api/auth/passkey/login/finish}.
 *
 * <p>{@code challengeId} is the opaque id returned by
 * {@code /api/auth/passkey/login/begin}. {@code responseJson} is the full
 * {@link com.yubico.webauthn.data.PublicKeyCredential} from
 * {@code navigator.credentials.get()}, JSON-serialized — standard WebAuthn
 * wire format; must be sent as a JSON string literal (CLAUDE.md DTO
 * discipline / #360).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebAuthnFinishAuthenticationRequest {

    @NotBlank(message = "challengeId is required")
    private String challengeId;

    @NotBlank(message = "responseJson is required")
    private String responseJson;
}
