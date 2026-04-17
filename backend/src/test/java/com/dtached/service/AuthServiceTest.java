package com.dtached.service;

import com.dtached.dto.AuthResponse;
import com.dtached.dto.RegisterRequest;
import com.dtached.exception.UserNotFoundException;
import com.dtached.model.User;
import com.dtached.model.enums.UserRole;
import com.dtached.auth.spring.jwt.DtachedJwtEncoder;
import com.dtached.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Covers the user-lifecycle methods AuthService still owns after the
 * RFC-D facade migration. Login/OAuth/2FA/refresh/logout assertions moved
 * to {@code DefaultAuthenticationFacadeTest} and the per-validator tests.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private com.dtached.repository.RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private DtachedJwtEncoder jwtEncoder;
    @Mock private EmailService emailService;
    @Mock private LoginTrackingService loginTrackingService;

    @InjectMocks private AuthService authService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .email("player@test.com")
                .passwordHash("hashed-password")
                .firstName("Test")
                .lastName("User")
                .role(UserRole.PLAYER)
                .emailConfirmed(true)
                .isActive(true)
                .userTag("TST001")
                .build();
    }

    // ─── Registration ───

    @Test
    void register_shouldCreateNewUser() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("new@test.com");
        request.setPassword("Passw0rd123");
        request.setFirstName("New");
        request.setLastName("User");

        when(userRepository.existsByEmail("new@test.com")).thenReturn(false);
        when(passwordEncoder.encode("Passw0rd123")).thenReturn("encoded-pw");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(2L);
            return u;
        });
        when(jwtEncoder.issueAccessToken(any(User.class))).thenReturn("jwt-token");

        AuthResponse response = authService.register(request);

        assertNotNull(response);
        assertEquals("new@test.com", response.getEmail());
        assertEquals("New", response.getFirstName());
        assertEquals("jwt-token", response.getToken());
        assertTrue(response.isNeedsRole()); // role is null after registration
        verify(userRepository).save(any(User.class));
    }

    @Test
    void register_shouldRejectDuplicateEmail() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("existing@test.com");
        request.setPassword("password123");
        request.setFirstName("Dup");
        request.setLastName("User");

        when(userRepository.existsByEmail("existing@test.com")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any());
    }

    // ─── Password Change ───

    @Test
    void changePassword_shouldSucceedWithCorrectCurrentPassword() {
        testUser.setTokenVersion(2);

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("current", "hashed-password")).thenReturn(true);
        when(passwordEncoder.encode("Newpass1ok")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(jwtEncoder.issueAccessToken(testUser)).thenReturn("new-token");

        AuthResponse response = authService.changePassword("player@test.com", "current", "Newpass1ok");

        assertNotNull(response);
        assertEquals(3, testUser.getTokenVersion());
        verify(refreshTokenRepository).revokeAllByUser(testUser);
        verify(userRepository).save(any(User.class));
    }

    @Test
    void changePassword_shouldRejectWrongCurrentPassword() {
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("wrong", "hashed-password")).thenReturn(false);

        assertThrows(BadCredentialsException.class,
                () -> authService.changePassword("player@test.com", "wrong", "newpass"));
    }

    @Test
    void changePassword_shouldRejectShortNewPassword() {
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("current", "hashed-password")).thenReturn(true);

        assertThrows(IllegalArgumentException.class,
                () -> authService.changePassword("player@test.com", "current", "short"));
    }

    // ─── Role Selection ───

    @Test
    void selectRole_shouldAllowPlayerRole() {
        User noRoleUser = User.builder()
                .id(3L).email("norole@test.com").role(null)
                .firstName("No").lastName("Role").emailConfirmed(true).build();

        when(userRepository.findByEmail("norole@test.com")).thenReturn(Optional.of(noRoleUser));
        when(userRepository.save(any(User.class))).thenReturn(noRoleUser);
        when(jwtEncoder.issueAccessToken(noRoleUser)).thenReturn("token");

        AuthResponse response = authService.selectRole("norole@test.com", "PLAYER");

        assertNotNull(response);
        verify(userRepository).save(any(User.class));
    }

    @Test
    void selectRole_shouldRejectAdminSelfSelect() {
        User noRoleUser = User.builder()
                .id(3L).email("norole@test.com").role(null)
                .firstName("No").lastName("Role").emailConfirmed(true).build();

        when(userRepository.findByEmail("norole@test.com")).thenReturn(Optional.of(noRoleUser));

        assertThrows(IllegalArgumentException.class,
                () -> authService.selectRole("norole@test.com", "ADMIN"));
    }

    @Test
    void selectRole_shouldRejectIfRoleAlreadySet() {
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));

        assertThrows(IllegalArgumentException.class,
                () -> authService.selectRole("player@test.com", "PLAYER"));
    }

    // ─── Force reset / reset-password flows ───

    @Test
    void forceResetPassword_shouldInvalidateExistingSessions() {
        testUser.setMustResetPassword(true);
        testUser.setTokenVersion(4);

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.encode("Newpass1ok")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(jwtEncoder.issueAccessToken(testUser)).thenReturn("jwt-token");

        AuthResponse response = authService.forceResetPassword("player@test.com", "Newpass1ok");

        assertNotNull(response);
        assertEquals(5, testUser.getTokenVersion());
        verify(refreshTokenRepository).revokeAllByUser(testUser);
    }

    @Test
    void resetPassword_shouldInvalidateExistingSessions() {
        testUser.setPasswordResetToken("reset-token");
        testUser.setPasswordResetExpiresAt(java.time.LocalDateTime.now().plusHours(1));
        testUser.setTokenVersion(1);

        when(userRepository.findByPasswordResetToken("reset-token")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.encode("Newpass1ok")).thenReturn("new-hash");

        authService.resetPassword("reset-token", "Newpass1ok");

        assertEquals(2, testUser.getTokenVersion());
        assertNull(testUser.getPasswordResetToken());
        verify(refreshTokenRepository).revokeAllByUser(testUser);
        verify(userRepository).save(testUser);
    }

    /**
     * Parity with register / forceResetPassword / changePassword — the
     * reset-via-token path must enforce the same strong-password policy
     * (Passay: 8–128 chars + 1 uppercase + 1 digit). Before PR #401 the
     * controller only checked length ≥ 8; this test locks in the service-
     * layer gate that brought reset in line with the rest.
     */
    @Test
    void resetPassword_shouldRejectWeakPassword() {
        assertThrows(IllegalArgumentException.class,
                () -> authService.resetPassword("reset-token", "alllower8"));

        verifyNoInteractions(userRepository);
    }

    // ─── getActiveSessions() ───

    @Test
    void getActiveSessions_shouldReturnSessionsWhenUserExists() {
        when(userRepository.findByEmail("player@test.com")).thenReturn(java.util.Optional.of(testUser));
        when(loginTrackingService.getRecentSessions(testUser)).thenReturn(java.util.List.of());

        var sessions = authService.getActiveSessions("player@test.com");

        assertNotNull(sessions);
        verify(loginTrackingService).getRecentSessions(testUser);
    }

    @Test
    void getActiveSessions_shouldThrowWhenUserNotFound() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(java.util.Optional.empty());

        assertThrows(UserNotFoundException.class,
                () -> authService.getActiveSessions("ghost@test.com"));
        verifyNoInteractions(loginTrackingService);
    }
}
