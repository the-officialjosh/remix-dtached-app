/**
 * Credential-verification strategies behind the authentication facade.
 *
 * <p>Each {@link com.dtached.auth.facade.CredentialValidator} in this
 * package is narrow — it owns verification for exactly one
 * {@link com.dtached.auth.facade.AuthCredential} variant and declares its
 * support via {@code supports()}. The facade dispatches by runtime class,
 * so adding a new auth mode is a zero-edit operation on the facade.
 *
 * <h2>WebAuthn security guarantees</h2>
 *
 * Signature verification for passkey assertions is performed by Yubico's
 * {@code com.yubico:webauthn-server-core}, wired through
 * {@link com.dtached.auth.facade.validator.WebAuthnRelyingPartyConfig}
 * and consumed by
 * {@link com.dtached.auth.facade.validator.WebAuthnValidator}. Do NOT
 * bypass this layer with hand-rolled checks — the RelyingParty is the
 * single authority for:
 *
 * <ul>
 *   <li>Cryptographic signature verification against the registered
 *       COSE public key</li>
 *   <li>Challenge match — the server-issued bytes must appear in the
 *       {@code clientDataJSON}</li>
 *   <li>Origin check against the configured RP origins</li>
 *   <li>RP-ID hash match in {@code authenticatorData}</li>
 *   <li>Signature-counter monotonicity (anti-clone replay defense)</li>
 *   <li>User-verification flag enforcement</li>
 * </ul>
 *
 * <p>Forged assertions fail closed; stale sign counts fail closed;
 * unknown origins fail closed; unknown credentials fail closed.
 * See {@code WebAuthnAssertionSecurityTest} for the full attack
 * matrix and acceptance criteria.
 *
 * <p>The persistence bridge is
 * {@link com.dtached.auth.facade.validator.DtachedCredentialRepository}
 * — it fails closed on any unparseable row (logs WARN, returns empty)
 * so users whose stored keys pre-date the Yubico migration must re-
 * register. This is an intentional trade-off from issue #354 — no
 * silent downgrade to lesser verification.
 */
package com.dtached.auth.facade.validator;
