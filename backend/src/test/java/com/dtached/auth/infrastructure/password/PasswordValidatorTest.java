package com.dtached.auth.infrastructure.password;

import com.dtached.auth.infrastructure.password.PasswordValidator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class PasswordValidatorTest {

    @Test
    void shouldAcceptStrongPassword() {
        assertNull(PasswordValidator.validate("Secure1Pass"));
    }

    @Test
    void shouldRejectNull() {
        assertThat(PasswordValidator.validate(null)).isNotNull();
    }

    @Test
    void shouldRejectEmptyString() {
        assertThat(PasswordValidator.validate("")).isNotNull();
    }

    @Test
    void shouldRejectShortPassword() {
        assertThat(PasswordValidator.validate("Ab1")).isNotNull();
    }

    @Test
    void shouldRejectExactly7Chars() {
        assertThat(PasswordValidator.validate("Abcdef1")).isNotNull();
    }

    @Test
    void shouldAcceptExactly8Chars() {
        assertNull(PasswordValidator.validate("Abcdefg1"));
    }

    @Test
    void shouldRejectNoUppercase() {
        String error = PasswordValidator.validate("alllowercase1");
        assertThat(error).isNotNull();
        assertThat(error.toLowerCase()).containsAnyOf("uppercase", "upper");
    }

    @Test
    void shouldRejectNoDigit() {
        String error = PasswordValidator.validate("NoDigitsHere");
        assertThat(error).isNotNull();
        assertThat(error.toLowerCase()).containsAnyOf("digit", "number");
    }

    @Test
    void shouldAcceptWithSpecialChars() {
        assertNull(PasswordValidator.validate("Str0ng!@#"));
    }

    @Test
    void requireStrong_shouldThrowForWeakPassword() {
        assertThrows(IllegalArgumentException.class,
                () -> PasswordValidator.requireStrong("weak"));
    }

    @Test
    void requireStrong_shouldNotThrowForStrongPassword() {
        assertDoesNotThrow(() -> PasswordValidator.requireStrong("Strong1Pass"));
    }
}
