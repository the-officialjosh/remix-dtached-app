package com.dtached.auth.application.facade;

/**
 * WebAuthn / passkey login credential.
 *
 * <p>{@code responseJson} is the raw client-supplied {@code PublicKeyCredential}
 * JSON from {@code navigator.credentials.get()} — the authenticator's
 * signed response over the server-issued challenge. The validator hands
 * this directly to Yubico's {@code RelyingParty.finishAssertion(...)} which
 * performs:
 * <ul>
 *   <li>Cryptographic signature verification against the registered public key</li>
 *   <li>Challenge match (the server-issued bytes must appear in clientDataJSON)</li>
 *   <li>Origin check against the configured RP origins</li>
 *   <li>RP-ID hash check in authenticatorData</li>
 *   <li>Signature-counter monotonicity (anti-clone replay defense)</li>
 * </ul>
 *
 * <p>{@code challengeId} is the opaque id the server returned from the
 * {@code /login/begin} step — the validator uses it to look up the stored
 * {@code AssertionRequest} for this ceremony. The actual challenge bytes
 * live inside {@code responseJson.response.clientDataJSON} and are
 * cross-checked there.
 *
 * <p>Client-supplied {@code signCount} is NO LONGER carried on this record —
 * the authenticator's signed {@code authenticatorData} is the only trusted
 * source for the count, and Yubico extracts it itself.
 */
public record WebAuthnCredential(
        String challengeId,
        String responseJson,
        AuthContext context
) implements AuthCredential {
}
