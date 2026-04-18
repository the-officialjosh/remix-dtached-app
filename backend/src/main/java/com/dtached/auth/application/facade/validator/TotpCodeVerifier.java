package com.dtached.auth.application.facade.validator;

import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.time.SystemTimeProvider;
import org.springframework.stereotype.Component;

/**
 * Verifies a 6-digit TOTP code against a user's stored secret.
 *
 * <p>Thin wrapper around the {@code dev.samstevens.totp} library — kept
 * as a bean so the {@link TotpValidator} can be unit-tested with a mock
 * instead of a real code generator.
 */
@Component
public class TotpCodeVerifier {

    private final CodeVerifier verifier = new DefaultCodeVerifier(
            new DefaultCodeGenerator(), new SystemTimeProvider());

    public boolean isValid(String secret, String code) {
        if (secret == null || secret.isBlank() || code == null || code.length() != 6) {
            return false;
        }
        return verifier.isValidCode(secret, code);
    }
}
