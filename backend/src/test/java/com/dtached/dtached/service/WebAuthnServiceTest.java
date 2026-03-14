package com.dtached.dtached.service;

import com.dtached.dtached.model.User;
import com.dtached.dtached.model.UserCredential;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.UserCredentialRepository;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.security.JwtService;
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
    @Mock private JwtService jwtService;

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

        Map<String, Object> options = webAuthnService.beginRegistration("user@test.com");

        assertNotNull(options);
        assertNotNull(options.get("challenge"));
        assertNotNull(options.get("rp"));
        assertNotNull(options.get("user"));
        assertNotNull(options.get("pubKeyCredParams"));
        assertEquals(60000, options.get("timeout"));
        assertEquals("none", options.get("attestation"));
    }

    @Test
    void beginRegistration_shouldIncludeRpInfo() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        when(credentialRepository.findByUserId(1L)).thenReturn(List.of());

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
        Map<String, Object> credential = Map.of(
                "id", "cred-id",
                "publicKey", "key",
                "displayName", "My Passkey"
        );

        assertThrows(RuntimeException.class,
                () -> webAuthnService.finishRegistration("user@test.com", credential));
    }

    @Test
    void finishRegistration_shouldSaveCredentialAfterBeginning() {
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        when(credentialRepository.findByUserId(1L)).thenReturn(List.of());
        when(credentialRepository.save(any(UserCredential.class))).thenAnswer(inv -> inv.getArgument(0));

        // Begin registration first to create pending challenge
        webAuthnService.beginRegistration("user@test.com");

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
        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(testUser));
        when(credentialRepository.findByUserId(1L)).thenReturn(List.of());

        webAuthnService.beginRegistration("user@test.com");

        Map<String, Object> credential = new HashMap<>();
        credential.put("id", "");

        assertThrows(RuntimeException.class,
                () -> webAuthnService.finishRegistration("user@test.com", credential));
    }

    // ─── Authentication ───

    @Test
    void beginAuthentication_shouldReturnChallenge() {
        Map<String, Object> options = webAuthnService.beginAuthentication();

        assertNotNull(options.get("challenge"));
        assertEquals("localhost", options.get("rpId"));
        assertEquals(60000, options.get("timeout"));
        assertEquals("required", options.get("userVerification"));
    }

    @Test
    void finishAuthentication_shouldThrowWithMissingCredentialId() {
        Map<String, Object> assertion = Map.of("challenge", "some-challenge");

        assertThrows(RuntimeException.class,
                () -> webAuthnService.finishAuthentication(assertion));
    }

    @Test
    void finishAuthentication_shouldThrowWithInvalidChallenge() {
        Map<String, Object> assertion = Map.of(
                "id", "cred-id",
                "challenge", "bogus-challenge"
        );

        assertThrows(RuntimeException.class,
                () -> webAuthnService.finishAuthentication(assertion));
    }

    @Test
    void finishAuthentication_shouldIssueJwtOnSuccess() {
        // Begin authentication to store a challenge
        Map<String, Object> options = webAuthnService.beginAuthentication();
        String challenge = (String) options.get("challenge");

        UserCredential cred = UserCredential.builder()
                .id(1L).userId(1L).credentialId("cred-id-abc").signCount(0L).build();
        when(credentialRepository.findByCredentialId("cred-id-abc")).thenReturn(Optional.of(cred));
        when(credentialRepository.save(any(UserCredential.class))).thenReturn(cred);
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(jwtService.generateToken("user@test.com", "PLAYER")).thenReturn("jwt-passkey");

        Map<String, Object> assertion = new HashMap<>();
        assertion.put("id", "cred-id-abc");
        assertion.put("challenge", challenge);
        assertion.put("signCount", 1);

        Map<String, Object> result = webAuthnService.finishAuthentication(assertion);

        assertEquals("jwt-passkey", result.get("token"));
        assertEquals("user@test.com", result.get("email"));
        assertEquals("PLAYER", result.get("role"));
    }

    @Test
    void finishAuthentication_shouldUpdateSignCount() {
        Map<String, Object> options = webAuthnService.beginAuthentication();
        String challenge = (String) options.get("challenge");

        UserCredential cred = UserCredential.builder()
                .id(1L).userId(1L).credentialId("cred-id").signCount(5L).build();
        when(credentialRepository.findByCredentialId("cred-id")).thenReturn(Optional.of(cred));
        when(credentialRepository.save(any(UserCredential.class))).thenReturn(cred);
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(jwtService.generateToken(anyString(), anyString())).thenReturn("token");

        Map<String, Object> assertion = new HashMap<>();
        assertion.put("id", "cred-id");
        assertion.put("challenge", challenge);
        assertion.put("signCount", 10);

        webAuthnService.finishAuthentication(assertion);

        assertEquals(10L, cred.getSignCount());
        verify(credentialRepository).save(cred);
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
