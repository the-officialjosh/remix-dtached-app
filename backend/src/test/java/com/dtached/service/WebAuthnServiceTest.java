package com.dtached.service;

import com.dtached.auth.facade.validator.WebAuthnChallengeStore;
import com.dtached.model.User;
import com.dtached.model.UserCredential;
import com.dtached.model.enums.UserRole;
import com.dtached.repository.UserCredentialRepository;
import com.dtached.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WebAuthnServiceTest {

    @Mock private UserCredentialRepository credentialRepository;
    @Mock private UserRepository userRepository;
    @Mock private WebAuthnChallengeStore challengeStore;

    @InjectMocks private WebAuthnService webAuthnService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .email("user@test.com")
                .firstName("Test")
                .lastName("User")
                .role(UserRole.PLAYER)
                .build();

        ReflectionTestUtils.setField(webAuthnService, "rpId", "localhost");
        ReflectionTestUtils.setField(webAuthnService, "rpName", "Dtached");
        ReflectionTestUtils.setField(webAuthnService, "origin", "http://localhost:5173");
    }

    // ─── Registration ───

    @Test
    void beginRegistration_shouldReturnValidOptions() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        when(credentialRepository.findByUserId(1L)).thenReturn(List.of());
        when(challengeStore.newChallenge()).thenReturn("ch1");

        Map<String, Object> options = webAuthnService.beginRegistration("user@test.com");

        assertNotNull(options);
        assertEquals("ch1", options.get("challenge"));
        assertNotNull(options.get("rp"));
        assertNotNull(options.get("user"));
        assertNotNull(options.get("pubKeyCredParams"));
        assertEquals(60000, options.get("timeout"));
        assertEquals("none", options.get("attestation"));
        verify(challengeStore).storeRegistrationChallenge("user@test.com", "ch1", 1L);
    }

    @Test
    void beginRegistration_shouldIncludeRpInfo() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        when(credentialRepository.findByUserId(1L)).thenReturn(List.of());
        when(challengeStore.newChallenge()).thenReturn("ch1");

        Map<String, Object> options = webAuthnService.beginRegistration("user@test.com");

        @SuppressWarnings("unchecked")
        Map<String, Object> rp = (Map<String, Object>) options.get("rp");
        assertEquals("Dtached", rp.get("name"));
        assertEquals("localhost", rp.get("id"));
    }

    @Test
    void beginRegistration_shouldExcludeExistingCredentials() {
        UserCredential existing = UserCredential.builder()
                .id(1L).userId(1L).credentialId("existing-id").build();
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        when(credentialRepository.findByUserId(1L)).thenReturn(List.of(existing));
        when(challengeStore.newChallenge()).thenReturn("ch1");

        Map<String, Object> options = webAuthnService.beginRegistration("user@test.com");

        assertNotNull(options.get("excludeCredentials"));
    }

    @Test
    void beginRegistration_shouldThrowForNonExistentUser() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> webAuthnService.beginRegistration("nobody@test.com"));
    }

    @Test
    void finishRegistration_shouldThrowWithoutPendingChallenge() {
        when(challengeStore.consumeRegistrationChallenge("user@test.com")).thenReturn(Optional.empty());

        Map<String, Object> credential = Map.of(
                "id", "cred-id",
                "publicKey", "key",
                "displayName", "My Passkey"
        );

        assertThrows(RuntimeException.class,
                () -> webAuthnService.finishRegistration("user@test.com", credential));
    }

    @Test
    void finishRegistration_shouldSaveCredential_whenChallengeIsPresent() {
        when(challengeStore.consumeRegistrationChallenge("user@test.com")).thenReturn(
                Optional.of(new WebAuthnChallengeStore.ChallengeData("ch1", 1L)));
        when(credentialRepository.save(any(UserCredential.class))).thenAnswer(inv -> inv.getArgument(0));

        Map<String, Object> credential = new HashMap<>();
        credential.put("id", "cred-id-123");
        credential.put("publicKey", "pk-data");
        credential.put("displayName", "My Passkey");

        boolean result = webAuthnService.finishRegistration("user@test.com", credential);

        assertTrue(result);
        verify(credentialRepository).save(any(UserCredential.class));
    }

    @Test
    void finishRegistration_shouldRejectBlankCredentialId() {
        when(challengeStore.consumeRegistrationChallenge("user@test.com")).thenReturn(
                Optional.of(new WebAuthnChallengeStore.ChallengeData("ch1", 1L)));

        Map<String, Object> credential = new HashMap<>();
        credential.put("id", "");

        assertThrows(RuntimeException.class,
                () -> webAuthnService.finishRegistration("user@test.com", credential));
    }

    // ─── Authentication Begin ───

    @Test
    void beginAuthentication_shouldReturnChallenge() {
        when(challengeStore.newChallenge()).thenReturn("auth-ch");

        Map<String, Object> options = webAuthnService.beginAuthentication();

        assertEquals("auth-ch", options.get("challenge"));
        assertEquals("localhost", options.get("rpId"));
        assertEquals(60000, options.get("timeout"));
        assertEquals("required", options.get("userVerification"));
        verify(challengeStore).storeAuthenticationChallenge("auth-ch");
    }

    // ─── Credential Management ───

    @Test
    void listCredentials_shouldReturnEmptyForNewUser() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        when(credentialRepository.findByUserId(1L)).thenReturn(List.of());

        List<Map<String, Object>> result = webAuthnService.listCredentials("user@test.com");

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void listCredentials_shouldReturnStoredCredentials() {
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
    void deleteCredential_shouldCallRepository() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));

        webAuthnService.deleteCredential("user@test.com", 42L);

        verify(credentialRepository).deleteByIdAndUserId(42L, 1L);
    }

    @Test
    void deleteCredential_shouldThrowForNonExistentUser() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(RuntimeException.class,
                () -> webAuthnService.deleteCredential("nobody@test.com", 1L));
    }
}
