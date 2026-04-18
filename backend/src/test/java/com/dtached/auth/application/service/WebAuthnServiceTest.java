package com.dtached.auth.application.service;

import com.dtached.auth.application.facade.validator.WebAuthnChallengeStore;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.entity.UserCredential;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.repository.UserCredentialRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yubico.webauthn.AssertionRequest;
import com.yubico.webauthn.RelyingParty;
import com.yubico.webauthn.StartAssertionOptions;
import com.yubico.webauthn.StartRegistrationOptions;
import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.data.PublicKeyCredentialCreationOptions;
import com.yubico.webauthn.data.PublicKeyCredentialRequestOptions;
import com.yubico.webauthn.data.RelyingPartyIdentity;
import com.yubico.webauthn.data.UserIdentity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.WebAuthnService;

@ExtendWith(MockitoExtension.class)
class WebAuthnServiceTest {

    @Mock private UserCredentialRepository credentialRepository;
    @Mock private UserRepository userRepository;
    @Mock private WebAuthnChallengeStore challengeStore;
    @Mock private RelyingParty relyingParty;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private WebAuthnService webAuthnService;

    @InjectMocks private WebAuthnService injected;

    private User testUser;

    @BeforeEach
    void setUp() {
        // Use explicit constructor wiring since ObjectMapper is a real bean
        webAuthnService = new WebAuthnService(
                credentialRepository, userRepository, challengeStore,
                relyingParty, objectMapper);

        testUser = User.builder()
                .id(1L)
                .email("user@test.com")
                .firstName("Test")
                .lastName("User")
                .role(UserRole.PLAYER)
                .build();
    }

    // ─── Registration ───

    @Test
    void beginRegistration_storesCeremonyAndReturnsYubicoJson() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        PublicKeyCredentialCreationOptions yubicoOptions = fixedCreationOptions();
        when(relyingParty.startRegistration(any(StartRegistrationOptions.class))).thenReturn(yubicoOptions);

        Map<String, Object> options = webAuthnService.beginRegistration("user@test.com");

        assertNotNull(options);
        assertNotNull(options.get("challenge"));
        assertNotNull(options.get("rp"));
        assertNotNull(options.get("user"));
        assertNotNull(options.get("pubKeyCredParams"));
        verify(challengeStore).storeRegistrationRequest(
                eq("user@test.com"),
                argThat(ceremony -> ceremony.userId().equals(1L) && ceremony.options() == yubicoOptions));
    }

    @Test
    void beginRegistration_throwsForNonExistentUser() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> webAuthnService.beginRegistration("nobody@test.com"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void finishRegistration_throwsWithoutPendingChallenge() {
        when(challengeStore.consumeRegistrationRequest("user@test.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> webAuthnService.finishRegistration("user@test.com", "{}", "key"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void finishRegistration_throwsBadRequestOnMalformedResponseJson() {
        when(challengeStore.consumeRegistrationRequest("user@test.com")).thenReturn(
                Optional.of(new WebAuthnChallengeStore.RegistrationCeremony(fixedCreationOptions(), 1L)));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> webAuthnService.finishRegistration("user@test.com", "not-json", "key"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    // ─── Authentication Begin ───

    @Test
    void beginAuthentication_storesAssertionRequestAndReturnsChallengeId() {
        // Use a real AssertionRequest so toCredentialsGetJson() produces
        // valid JSON — avoids deep mock stubbing.
        byte[] challenge = new byte[32];
        for (int i = 0; i < challenge.length; i++) challenge[i] = (byte) i;
        PublicKeyCredentialRequestOptions options = PublicKeyCredentialRequestOptions.builder()
                .challenge(new ByteArray(challenge))
                .rpId("localhost")
                .build();
        AssertionRequest assertionRequest = AssertionRequest.builder()
                .publicKeyCredentialRequestOptions(options)
                .build();
        when(relyingParty.startAssertion(any(StartAssertionOptions.class))).thenReturn(assertionRequest);
        when(challengeStore.newChallengeId()).thenReturn("opaque-id-123");

        Map<String, Object> payload = webAuthnService.beginAuthentication();

        assertEquals("opaque-id-123", payload.get("challengeId"));
        assertNotNull(payload.get("publicKeyCredentialRequestOptions"));
        verify(challengeStore).storeAssertionRequest("opaque-id-123", assertionRequest);
    }

    // ─── Credential Management ───

    @Test
    void listCredentials_returnsEmptyForNewUser() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        when(credentialRepository.findByUserId(1L)).thenReturn(List.of());

        List<Map<String, Object>> result = webAuthnService.listCredentials("user@test.com");

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void listCredentials_returnsStoredCredentials() {
        UserCredential cred = UserCredential.builder()
                .id(1L).userId(1L).credentialId("cred-id")
                .displayName("My Passkey").createdAt(LocalDateTime.now()).build();
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        when(credentialRepository.findByUserId(1L)).thenReturn(List.of(cred));

        List<Map<String, Object>> result = webAuthnService.listCredentials("user@test.com");

        assertEquals(1, result.size());
        assertEquals("My Passkey", result.get(0).get("displayName"));
    }

    @Test
    void deleteCredential_callsRepository() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));

        webAuthnService.deleteCredential("user@test.com", 42L);

        verify(credentialRepository).deleteByIdAndUserId(42L, 1L);
    }

    @Test
    void deleteCredential_throwsForNonExistentUser() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> webAuthnService.deleteCredential("nobody@test.com", 1L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    // ─── Helpers ─────────────────────────────────────────────────────────

    private PublicKeyCredentialCreationOptions fixedCreationOptions() {
        byte[] challenge = new byte[32];
        for (int i = 0; i < challenge.length; i++) challenge[i] = (byte) i;
        return PublicKeyCredentialCreationOptions.builder()
                .rp(RelyingPartyIdentity.builder().id("localhost").name("Dtached").build())
                .user(UserIdentity.builder()
                        .name("user@test.com")
                        .displayName("Test User")
                        .id(new ByteArray(new byte[]{0, 0, 0, 0, 0, 0, 0, 1}))
                        .build())
                .challenge(new ByteArray(challenge))
                .pubKeyCredParams(List.of())
                .build();
    }
}
