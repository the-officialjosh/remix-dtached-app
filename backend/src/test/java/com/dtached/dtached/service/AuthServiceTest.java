package com.dtached.dtached.service;

import com.dtached.dtached.dto.AuthResponse;
import com.dtached.dtached.dto.LoginRequest;
import com.dtached.dtached.dto.RegisterRequest;
import com.dtached.dtached.model.User;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.security.JwtService;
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

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private com.dtached.dtached.repository.RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private EmailService emailService;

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
        when(jwtService.generateToken(eq("new@test.com"), anyString(), anyInt())).thenReturn("jwt-token");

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

    // ─── Login ───

    @Test
    void login_shouldReturnTokenForValidCredentials() {
        LoginRequest request = new LoginRequest();
        request.setEmail("player@test.com");
        request.setPassword("correct-password");

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("correct-password", "hashed-password")).thenReturn(true);
        when(jwtService.generateToken(eq("player@test.com"), eq("PLAYER"), anyInt())).thenReturn("jwt-token");

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("jwt-token", response.getToken());
        assertEquals("PLAYER", response.getRole());
    }

    @Test
    void login_shouldRejectInvalidPassword() {
        LoginRequest request = new LoginRequest();
        request.setEmail("player@test.com");
        request.setPassword("wrong-password");

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("wrong-password", "hashed-password")).thenReturn(false);

        assertThrows(BadCredentialsException.class, () -> authService.login(request));
    }

    @Test
    void login_shouldRejectNonExistentUser() {
        LoginRequest request = new LoginRequest();
        request.setEmail("nobody@test.com");
        request.setPassword("any");

        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class, () -> authService.login(request));
    }

    @Test
    void login_shouldRejectDeactivatedAccount() {
        testUser.setIsActive(false);

        LoginRequest request = new LoginRequest();
        request.setEmail("player@test.com");
        request.setPassword("correct-password");

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("correct-password", "hashed-password")).thenReturn(true);

        assertThrows(BadCredentialsException.class, () -> authService.login(request));
    }

    // ─── Password Change ───

    @Test
    void changePassword_shouldSucceedWithCorrectCurrentPassword() {
        testUser.setTokenVersion(2);

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("current", "hashed-password")).thenReturn(true);
        when(passwordEncoder.encode("Newpass1ok")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(jwtService.generateToken("player@test.com", "PLAYER", 3)).thenReturn("new-token");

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
        when(jwtService.generateToken(eq("norole@test.com"), eq("PLAYER"), anyInt())).thenReturn("token");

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

    // ─── 2FA Login Flow ───

    @Test
    void login_shouldReturnRequires2faWhenEnabled() {
        testUser.setTwoFactorEnabled(true);

        LoginRequest request = new LoginRequest();
        request.setEmail("player@test.com");
        request.setPassword("correct-password");

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("correct-password", "hashed-password")).thenReturn(true);

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertTrue(response.isRequires2fa());
        assertNull(response.getToken()); // No JWT issued yet
        assertEquals("player@test.com", response.getEmail());
    }

    @Test
    void login_shouldNotRequire2faWhenDisabled() {
        testUser.setTwoFactorEnabled(false);

        LoginRequest request = new LoginRequest();
        request.setEmail("player@test.com");
        request.setPassword("correct-password");

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("correct-password", "hashed-password")).thenReturn(true);
        when(jwtService.generateToken(eq("player@test.com"), eq("PLAYER"), anyInt())).thenReturn("jwt-token");

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertFalse(response.isRequires2fa());
        assertEquals("jwt-token", response.getToken());
    }

    @Test
    void verify2faLogin_shouldIssueTokenForUser() {
        testUser.setTwoFactorEnabled(true);

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(jwtService.generateToken(eq("player@test.com"), eq("PLAYER"), anyInt())).thenReturn("2fa-jwt");

        AuthResponse response = authService.verify2faLogin("player@test.com", "123456");

        assertNotNull(response);
        assertEquals("2fa-jwt", response.getToken());
        assertEquals("player@test.com", response.getEmail());
    }

    @Test
    void verify2faLogin_shouldThrowWhen2faNotEnabled() {
        testUser.setTwoFactorEnabled(false);
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));

        assertThrows(IllegalStateException.class,
                () -> authService.verify2faLogin("player@test.com", "123456"));
    }

    @Test
    void verify2faLogin_shouldThrowForNonExistentUser() {
        when(userRepository.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        assertThrows(BadCredentialsException.class,
                () -> authService.verify2faLogin("nobody@test.com", "123456"));
    }

    @Test
    void forceResetPassword_shouldInvalidateExistingSessions() {
        testUser.setMustResetPassword(true);
        testUser.setTokenVersion(4);

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.encode("Newpass1ok")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(jwtService.generateToken("player@test.com", "PLAYER", 5)).thenReturn("jwt-token");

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
}
