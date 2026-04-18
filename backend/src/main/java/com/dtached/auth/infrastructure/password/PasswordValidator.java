package com.dtached.auth.infrastructure.password;

import org.passay.*;

import java.util.List;

/**
 * Password strength validation utility using Passay library.
 * Rules: min 8 chars, at least 1 uppercase letter, at least 1 digit.
 */
public final class PasswordValidator {

    private PasswordValidator() {} // utility class

    private static final org.passay.PasswordValidator VALIDATOR = new org.passay.PasswordValidator(List.of(
            new LengthRule(8, 128),
            new CharacterRule(EnglishCharacterData.UpperCase, 1),
            new CharacterRule(EnglishCharacterData.Digit, 1)
    ));

    /**
     * Validate password strength. Returns null if valid, or a descriptive error message.
     */
    public static String validate(String password) {
        if (password == null || password.isEmpty()) {
            return "Password must be at least 8 characters";
        }

        RuleResult result = VALIDATOR.validate(new PasswordData(password));
        if (result.isValid()) {
            return null;
        }

        // Return the first failure message
        List<String> messages = VALIDATOR.getMessages(result);
        return messages.isEmpty() ? "Password does not meet requirements" : messages.getFirst();
    }

    /**
     * Throws IllegalArgumentException if password is invalid.
     */
    public static void requireStrong(String password) {
        String error = validate(password);
        if (error != null) {
            throw new IllegalArgumentException(error);
        }
    }
}
