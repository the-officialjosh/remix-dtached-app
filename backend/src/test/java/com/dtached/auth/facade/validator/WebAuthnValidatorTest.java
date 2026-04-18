package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.entity.UserCredential;
import com.dtached.auth.infrastructure.repository.UserCredentialRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.yubico.webauthn.AssertionRequest;
import com.yubico.webauthn.AssertionResult;
import com.yubico.webauthn.FinishAssertionOptions;
import com.yubico.webauthn.RegisteredCredential;
import com.yubico.webauthn.RelyingParty;
import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.exception.AssertionFailedException;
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

/**
 * Smoke-level unit tests for {@link WebAuthnValidator} — contract checks
 * around malformed input, missing challenge, and the happy path where
 * Yubico reports success.
 *
 * <p>Real cryptographic signature verification (forged assertions, replay
 * defense, origin and RP-ID mismatch) lives in
 * {@link com.dtached.auth.application.facade.validator.WebAuthnAssertionSecurityTest}.
 */
@ExtendWith(MockitoExtension.class)
class WebAuthnValidatorTest {

    @Mock private RelyingParty relyingParty;
    @Mock private WebAuthnChallengeStore challengeStore;
    @Mock private UserCredentialRepository credentialRepository;
    @Mock private UserRepository userRepository;
    @InjectMocks private WebAuthnValidator validator;

    /**
     * Minimum structurally-valid assertion JSON so
     * {@code PublicKeyCredential.parseAssertionResponseJson(...)} succeeds.
     * AuthenticatorData is 37 bytes (32 rpIdHash + 1 flags + 4 signCount) of
     * zeroes; clientDataJSON is a base64url-encoded {}; signature is a
     * non-empty byte array. The values are NOT cryptographically valid —
     * this test uses a mocked {@link RelyingParty} that short-circuits the
     * real verification. Real-crypto coverage lives in
     * {@link WebAuthnAssertionSecurityTest}.
     */
    private static final String VALID_RESPONSE_JSON;
    static {
        String rawId = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(new byte[]{1, 2, 3, 4});
        String authData = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(new byte[37]);
        String clientDataBody = "{\"type\":\"webauthn.get\",\"challenge\":\"AAAA\",\"origin\":\"http://localhost\"}";
        String clientData = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(clientDataBody.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String signature = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(new byte[]{9, 9, 9, 9});
        VALID_RESPONSE_JSON = """
                {
                  "id": "%s",
                  "rawId": "%s",
                  "response": {
                    "authenticatorData": "%s",
                    "clientDataJSON": "%s",
                    "signature": "%s"
                  },
                  "type": "public-key",
                  "clientExtensionResults": {}
                }""".formatted(rawId, rawId, authData, clientData, signature);
    }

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
                .credentialId("AQIDBA")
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
                new WebAuthnCredential("", "", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.MALFORMED_REQUEST, rejected.reason());
        verifyNoInteractions(challengeStore, credentialRepository, userRepository, relyingParty);
    }

    @Test
    void validate_returnsInvalidAssertion_whenChallengeUnknown() {
        when(challengeStore.consumeAssertionRequest("ch1")).thenReturn(Optional.empty());

        var outcome = validator.validate(
                new WebAuthnCredential("ch1", VALID_RESPONSE_JSON, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason());
        verifyNoInteractions(relyingParty);
    }

    @Test
    void validate_returnsMalformed_whenResponseJsonUnparseable() {
        when(challengeStore.consumeAssertionRequest("ch1"))
                .thenReturn(Optional.of(mock(AssertionRequest.class)));

        var outcome = validator.validate(
                new WebAuthnCredential("ch1", "not-json", AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.MALFORMED_REQUEST, rejected.reason());
    }

    @Test
    void validate_returnsInvalidAssertion_whenYubicoThrows() throws AssertionFailedException {
        when(challengeStore.consumeAssertionRequest("ch1"))
                .thenReturn(Optional.of(mock(AssertionRequest.class)));
        when(relyingParty.finishAssertion(any(FinishAssertionOptions.class)))
                .thenThrow(new AssertionFailedException("bad signature"));

        var outcome = validator.validate(
                new WebAuthnCredential("ch1", VALID_RESPONSE_JSON, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason());
    }

    @Test
    void validate_returnsInvalidAssertion_whenYubicoIsSuccessFalse() throws AssertionFailedException {
        when(challengeStore.consumeAssertionRequest("ch1"))
                .thenReturn(Optional.of(mock(AssertionRequest.class)));
        AssertionResult result = stubResult(false, new ByteArray(new byte[]{0, 0, 0, 0}), 5L);
        when(relyingParty.finishAssertion(any(FinishAssertionOptions.class))).thenReturn(result);

        var outcome = validator.validate(
                new WebAuthnCredential("ch1", VALID_RESPONSE_JSON, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.INVALID_ASSERTION, rejected.reason());
    }

    @Test
    void validate_returnsUnknownPrincipal_whenUserMissing() throws Exception {
        when(challengeStore.consumeAssertionRequest("ch1"))
                .thenReturn(Optional.of(mock(AssertionRequest.class)));
        AssertionResult result = stubResult(true, ByteArray.fromBase64Url("AQIDBA"), 6L);
        when(relyingParty.finishAssertion(any(FinishAssertionOptions.class))).thenReturn(result);
        when(credentialRepository.findByCredentialId("AQIDBA")).thenReturn(Optional.of(cred));
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        var outcome = validator.validate(
                new WebAuthnCredential("ch1", VALID_RESPONSE_JSON, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.UNKNOWN_PRINCIPAL, rejected.reason());
    }

    @Test
    void validate_returnsDeactivated_whenUserInactive() throws Exception {
        user.setIsActive(false);
        when(challengeStore.consumeAssertionRequest("ch1"))
                .thenReturn(Optional.of(mock(AssertionRequest.class)));
        AssertionResult result = stubResult(true, ByteArray.fromBase64Url("AQIDBA"), 6L);
        when(relyingParty.finishAssertion(any(FinishAssertionOptions.class))).thenReturn(result);
        when(credentialRepository.findByCredentialId("AQIDBA")).thenReturn(Optional.of(cred));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        var outcome = validator.validate(
                new WebAuthnCredential("ch1", VALID_RESPONSE_JSON, AuthContext.empty()));

        var rejected = assertInstanceOf(CredentialValidator.ValidationOutcome.Rejected.class, outcome);
        assertEquals(AuthFailureReason.ACCOUNT_DEACTIVATED, rejected.reason());
    }

    @Test
    void validate_returnsVerified_andPersistsYubicoSignCount() throws Exception {
        when(challengeStore.consumeAssertionRequest("ch1"))
                .thenReturn(Optional.of(mock(AssertionRequest.class)));
        AssertionResult result = stubResult(true, ByteArray.fromBase64Url("AQIDBA"), 42L);
        when(relyingParty.finishAssertion(any(FinishAssertionOptions.class))).thenReturn(result);
        when(credentialRepository.findByCredentialId("AQIDBA")).thenReturn(Optional.of(cred));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        var outcome = validator.validate(
                new WebAuthnCredential("ch1", VALID_RESPONSE_JSON, AuthContext.empty()));

        var verified = assertInstanceOf(CredentialValidator.ValidationOutcome.Verified.class, outcome);
        assertEquals(AuthMethod.WEBAUTHN, verified.method());
        assertEquals(user, verified.user());
        assertFalse(verified.requiresSecondFactor());
        assertEquals(42L, cred.getSignCount(),
                "sign count must come from authenticator-signed data, not the client body");
        verify(credentialRepository).save(cred);
    }

    private static AssertionResult stubResult(boolean success, ByteArray credentialId, long signCount) {
        AssertionResult result = mock(AssertionResult.class);
        lenient().when(result.isSuccess()).thenReturn(success);
        lenient().when(result.getCredentialId()).thenReturn(credentialId);
        lenient().when(result.getSignatureCount()).thenReturn(signCount);
        lenient().when(result.getCredential()).thenReturn(mock(RegisteredCredential.class));
        return result;
    }
}
