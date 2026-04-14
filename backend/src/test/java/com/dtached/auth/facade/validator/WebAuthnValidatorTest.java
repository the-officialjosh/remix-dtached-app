package com.dtached.auth.facade.validator;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthFailureReason;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.facade.CredentialValidator;
import com.dtached.auth.facade.WebAuthnCredential;
import com.dtached.model.User;
import com.dtached.model.UserCredential;
import com.dtached.repository.UserCredentialRepository;
import com.dtached.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebAuthnValidatorTest {

    @Mock private WebAuthnChallengeStore challengeStore;
    @Mock private UserCredentialRepository credentialRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private WebAuthnValidator validator;

    private User user;
    private UserCredential cred;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(1L)
                .email("p@test.com")
                .isActive(true)
                .build();
        cred = UserCredential.builder()
                .id(10L)
                .userId(1L)
                .credentialId("credA")
                .signCount(5L)
                .build();
    }

    @Test
    void supports_returnsWebAuthnCredentialClass() {
        assertEquals(WebAuthnCredential.class, validator.supports());
    }

    @Test
    void validate_returnsMalformed_whenFieldsBlank() {
        var outcome = validator.validate(
                new WebAuthnCredential("", "", null, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.MALFORMED_REQUEST, rejected.reason());
        verifyNoInteractions(challengeStore, credentialRepository, userRepository);
    }

    @Test
    void validate_returnsInvalidAssertion_whenChallengeUnknown() {
        when(challengeStore.consumeAuthenticationChallenge("ch1")).thenReturn(Optional.empty());

        var outcome = validator.validate(
                new WebAuthnCredential("credA", "ch1", 6L, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason());
    }

    @Test
    void validate_returnsInvalidAssertion_whenCredentialUnknown() {
        when(challengeStore.consumeAuthenticationChallenge("ch1"))
                .thenReturn(Optional.of(new WebAuthnChallengeStore.ChallengeData("ch1", null)));
        when(credentialRepository.findByCredentialId("credA")).thenReturn(Optional.empty());

        var outcome = validator.validate(
                new WebAuthnCredential("credA", "ch1", 6L, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason());
    }

    @Test
    void validate_returnsUnknownPrincipal_whenUserMissing() {
        when(challengeStore.consumeAuthenticationChallenge("ch1"))
                .thenReturn(Optional.of(new WebAuthnChallengeStore.ChallengeData("ch1", null)));
        when(credentialRepository.findByCredentialId("credA")).thenReturn(Optional.of(cred));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        var outcome = validator.validate(
                new WebAuthnCredential("credA", "ch1", 6L, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.UNKNOWN_PRINCIPAL, rejected.reason());
    }

    @Test
    void validate_returnsDeactivated_whenUserInactive() {
        user.setIsActive(false);
        when(challengeStore.consumeAuthenticationChallenge("ch1"))
                .thenReturn(Optional.of(new WebAuthnChallengeStore.ChallengeData("ch1", null)));
        when(credentialRepository.findByCredentialId("credA")).thenReturn(Optional.of(cred));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        var outcome = validator.validate(
                new WebAuthnCredential("credA", "ch1", 6L, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.ACCOUNT_DEACTIVATED, rejected.reason());
    }

    @Test
    void validate_returnsVerified_andUpdatesSignCount() {
        when(challengeStore.consumeAuthenticationChallenge("ch1"))
                .thenReturn(Optional.of(new WebAuthnChallengeStore.ChallengeData("ch1", null)));
        when(credentialRepository.findByCredentialId("credA")).thenReturn(Optional.of(cred));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        var outcome = validator.validate(
                new WebAuthnCredential("credA", "ch1", 7L, AuthContext.empty()));

        var verified = assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertEquals(AuthMethod.WEBAUTHN, verified.method());
        assertEquals(user, verified.user());
        assertFalse(verified.requiresSecondFactor());
        assertEquals(7L, cred.getSignCount());
        verify(credentialRepository).save(cred);
    }

    @Test
    void validate_skipsSignCountUpdate_whenNull() {
        when(challengeStore.consumeAuthenticationChallenge("ch1"))
                .thenReturn(Optional.of(new WebAuthnChallengeStore.ChallengeData("ch1", null)));
        when(credentialRepository.findByCredentialId("credA")).thenReturn(Optional.of(cred));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        validator.validate(new WebAuthnCredential("credA", "ch1", null, AuthContext.empty()));

        // sign count is unchanged from the stored 5L
        assertEquals(5L, cred.getSignCount());
        verify(credentialRepository, never()).save(any());
    }
}
