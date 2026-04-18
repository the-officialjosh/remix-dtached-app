package com.dtached.auth.application.facade;

/**
 * Second-factor mechanisms available to a user during step-up authentication.
 *
 * <p>Returned alongside a {@link AuthResult.TwoFactorRequired} result so the
 * client can prompt for the correct input. Extensible without breaking API.
 */
public enum TwoFactorMethod {
    TOTP
}
