package com.dtached.auth.application.facade;

import com.dtached.auth.domain.entity.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Contract test for {@link CredentialValidator.ValidationOutcome.Verified}
 * record invariants (tracks #388).
 *
 * <p>The {@code AuthMethod} is load-bearing data: it flows into audit rows,
 * login-tracking records, and the {@link AuthResult.Authenticated} the caller
 * receives. Silent {@code null → PASSWORD} fallbacks elsewhere in the pipeline
 * were hiding a contract violation; this test pins the record's canonical
 * constructor to the non-null contract so the fallbacks can be removed.
 */
class ValidationOutcomeTest {

    @Test
    void verified_rejectsNullAuthMethod() {
        User user = User.builder().id(1L).email("x@test.com").build();

        assertThrows(NullPointerException.class,
                () -> new CredentialValidator.ValidationOutcome.Verified(user, null, false));
    }

    @Test
    void verified_rejectsNullUser() {
        assertThrows(NullPointerException.class,
                () -> new CredentialValidator.ValidationOutcome.Verified(null, AuthMethod.PASSWORD, false));
    }
}
