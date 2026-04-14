package com.dtached.auth.facade;

import com.dtached.model.User;

/**
 * Strategy SPI for verifying a single {@link AuthCredential} variant.
 *
 * <p>Implementations are {@code @Component}s collected into a Spring-wired
 * registry by {@link AuthValidatorConfig}. The facade looks up validators
 * by {@link #supports()} — no constructor-injected field per credential
 * type — so adding a 5th mode requires zero facade edits.
 *
 * <p>Validators are INTENTIONALLY narrow:
 * <ul>
 *   <li>They do NOT touch lockout counters, refresh tokens, login sessions,
 *       audit logs, or JWT issuance — those are facade concerns.</li>
 *   <li>They MAY read/write credential-specific state (WebAuthn sign-count,
 *       TOTP secret) that no other component cares about.</li>
 *   <li>They MAY declare {@code requiresSecondFactor=true} on the verified
 *       user — the facade will convert this to a {@code TwoFactorRequired}
 *       outcome instead of issuing tokens.</li>
 * </ul>
 *
 * @param <C> the credential variant this validator handles
 */
public interface CredentialValidator<C extends AuthCredential> {

    /** Credential class this validator handles; used for registry lookup. */
    Class<C> supports();

    /**
     * Perform verification. Must be side-effect-light and NEVER issue tokens
     * or mutate lockout state — that is the facade's responsibility.
     */
    ValidationOutcome validate(C credential);

    /**
     * Sealed outcome type returned by a validator.
     *
     * <p>{@link Verified} means the credential was accepted and identifies
     * the {@link User}; the facade takes over from here. {@link Rejected}
     * carries an {@link AuthFailureReason} so the facade can map to the
     * right {@link AuthResult.Failed} status.
     */
    sealed interface ValidationOutcome {
        record Verified(User user, AuthMethod method, boolean requiresSecondFactor)
                implements ValidationOutcome {
        }

        record Rejected(AuthFailureReason reason) implements ValidationOutcome {
        }
    }
}
