package com.dtached.auth.application.service;

import com.dtached.notification.port.EmailPort;

import com.dtached.auth.api.response.AuthResponse;
import com.dtached.auth.api.request.RegisterRequest;
import com.dtached.auth.domain.event.EmailVerified;
import com.dtached.auth.domain.event.PasswordChangeSource;
import com.dtached.auth.domain.event.PasswordChanged;
import com.dtached.auth.domain.event.PasswordResetRequested;
import com.dtached.auth.domain.exception.EmailAlreadyVerifiedException;
import com.dtached.auth.infrastructure.security.InvalidTokenException;
import com.dtached.auth.infrastructure.security.TokenExpiredException;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import com.dtached.auth.application.service.AuthService;
import com.dtached.auth.application.service.LoginTrackingService;

/**
 * Covers the user-lifecycle methods AuthService still owns after the
 * RFC-D facade migration. Login/OAuth/2FA/refresh/logout assertions moved
 * to {@code DefaultAuthenticationFacadeTest} and the per-validator tests.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private com.dtached.auth.infrastructure.repository.RefreshTokenRepository refreshTokenRepository;
    @Mock private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    @Mock private DtachedJwtEncoder jwtEncoder;
    @Mock private EmailPort emailPort;
    @Mock private LoginTrackingService loginTrackingService;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private com.dtached.player.application.service.PlayerCrudService playerCrudService;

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

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.register(request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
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
    void changePassword_shouldPublishPasswordChangedEvent() {
        testUser.setTokenVersion(0);

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("current", "hashed-password")).thenReturn(true);
        when(passwordEncoder.encode("Newpass1ok")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(jwtEncoder.issueAccessToken(testUser)).thenReturn("new-token");

        authService.changePassword("player@test.com", "current", "Newpass1ok");

        ArgumentCaptor<PasswordChanged> captor = ArgumentCaptor.forClass(PasswordChanged.class);
        verify(eventPublisher).publishEvent(captor.capture());
        PasswordChanged event = captor.getValue();
        assertEquals(1L, event.userId());
        assertEquals("player@test.com", event.email());
        assertEquals(PasswordChangeSource.CHANGE_PASSWORD, event.source());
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

        // PasswordValidator.requireStrong is the single policy owner — it throws
        // IllegalArgumentException, which GlobalExceptionHandler maps to HTTP 400.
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

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.selectRole("norole@test.com", "ADMIN"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void selectRole_shouldRejectIfRoleAlreadySet() {
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> authService.selectRole("player@test.com", "PLAYER"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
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
    void forceResetPassword_shouldPublishPasswordChangedEvent() {
        testUser.setMustResetPassword(true);
        testUser.setTokenVersion(0);

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.encode("Newpass1ok")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(jwtEncoder.issueAccessToken(testUser)).thenReturn("jwt-token");

        authService.forceResetPassword("player@test.com", "Newpass1ok");

        ArgumentCaptor<PasswordChanged> captor = ArgumentCaptor.forClass(PasswordChanged.class);
        verify(eventPublisher).publishEvent(captor.capture());
        PasswordChanged event = captor.getValue();
        assertEquals(1L, event.userId());
        assertEquals(PasswordChangeSource.FORCE_RESET, event.source());
    }

    @Test
    void resetPassword_shouldInvalidateExistingSessions() {
        testUser.setPasswordResetToken("reset-token");
        testUser.setPasswordResetExpiresAt(LocalDateTime.now().plusHours(1));
        testUser.setTokenVersion(1);

        when(userRepository.findByPasswordResetToken("reset-token")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.encode("Newpass1ok")).thenReturn("new-hash");

        authService.resetPassword("reset-token", "Newpass1ok");

        assertEquals(2, testUser.getTokenVersion());
        assertNull(testUser.getPasswordResetToken());
        verify(refreshTokenRepository).revokeAllByUser(testUser);
        verify(userRepository).save(testUser);
    }

    @Test
    void resetPassword_shouldPublishPasswordChangedEvent() {
        testUser.setPasswordResetToken("reset-token");
        testUser.setPasswordResetExpiresAt(LocalDateTime.now().plusHours(1));
        testUser.setTokenVersion(0);

        when(userRepository.findByPasswordResetToken("reset-token")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.encode("Newpass1ok")).thenReturn("new-hash");

        authService.resetPassword("reset-token", "Newpass1ok");

        ArgumentCaptor<PasswordChanged> captor = ArgumentCaptor.forClass(PasswordChanged.class);
        verify(eventPublisher).publishEvent(captor.capture());
        PasswordChanged event = captor.getValue();
        assertEquals(1L, event.userId());
        assertEquals(PasswordChangeSource.SELF_RESET, event.source());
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

    @Test
    void resetPassword_shouldThrowInvalidTokenForBadToken() {
        when(userRepository.findByPasswordResetToken("bad-token")).thenReturn(Optional.empty());

        assertThrows(InvalidTokenException.class,
                () -> authService.resetPassword("bad-token", "Newpass1ok"));
    }

    @Test
    void resetPassword_shouldThrowTokenExpiredForExpiredToken() {
        testUser.setPasswordResetToken("expired-token");
        testUser.setPasswordResetExpiresAt(LocalDateTime.now().minusMinutes(1));

        when(userRepository.findByPasswordResetToken("expired-token")).thenReturn(Optional.of(testUser));

        assertThrows(TokenExpiredException.class,
                () -> authService.resetPassword("expired-token", "Newpass1ok"));
    }

    // ─── requestPasswordReset (event publishing) ───

    @Test
    void requestPasswordReset_shouldPublishPasswordResetRequestedEvent() {
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(userRepository.save(any(User.class))).thenReturn(testUser);

        authService.requestPasswordReset("player@test.com");

        ArgumentCaptor<PasswordResetRequested> captor = ArgumentCaptor.forClass(PasswordResetRequested.class);
        verify(eventPublisher).publishEvent(captor.capture());
        PasswordResetRequested event = captor.getValue();
        assertEquals(1L, event.userId());
        assertEquals("player@test.com", event.email());
        assertNotNull(event.resetToken());
    }

    @Test
    void requestPasswordReset_shouldNotPublishEventForUnknownEmail() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        // Should not throw; anti-enumeration: silently returns
        authService.requestPasswordReset("ghost@test.com");

        verify(eventPublisher, never()).publishEvent(any());
    }

    // ─── confirmEmail (event publishing) ───

    @Test
    void confirmEmail_shouldPublishEmailVerifiedEvent() {
        testUser.setEmailConfirmed(false);
        testUser.setConfirmationToken("confirm-token");
        testUser.setConfirmationExpiresAt(LocalDateTime.now().plusHours(1));

        when(userRepository.findByConfirmationToken("confirm-token")).thenReturn(Optional.of(testUser));
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(jwtEncoder.issueAccessToken(testUser)).thenReturn("jwt-token");

        authService.confirmEmail("confirm-token");

        ArgumentCaptor<EmailVerified> captor = ArgumentCaptor.forClass(EmailVerified.class);
        verify(eventPublisher).publishEvent(captor.capture());
        EmailVerified event = captor.getValue();
        assertEquals(1L, event.userId());
        assertEquals("player@test.com", event.email());
    }

    @Test
    void confirmEmail_shouldThrowInvalidTokenForBadToken() {
        when(userRepository.findByConfirmationToken("bad-token")).thenReturn(Optional.empty());

        assertThrows(InvalidTokenException.class,
                () -> authService.confirmEmail("bad-token"));
    }

    @Test
    void confirmEmail_shouldThrowTokenExpiredForExpiredToken() {
        testUser.setEmailConfirmed(false);
        testUser.setConfirmationToken("expired-token");
        testUser.setConfirmationExpiresAt(LocalDateTime.now().minusMinutes(1));

        when(userRepository.findByConfirmationToken("expired-token")).thenReturn(Optional.of(testUser));

        assertThrows(TokenExpiredException.class,
                () -> authService.confirmEmail("expired-token"));
    }

    // ─── resendConfirmation ───

    @Test
    void resendConfirmation_shouldThrowWhenEmailAlreadyConfirmed() {
        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        // testUser.emailConfirmed = true from setUp()

        assertThrows(EmailAlreadyVerifiedException.class,
                () -> authService.resendConfirmation("player@test.com"));
    }

    /**
     * Happy-path: an unverified user gets a freshly-minted confirmation token,
     * the user is re-saved with the new token + expiry, and the email service
     * is invoked. resendConfirmation sends the email directly rather than
     * publishing a domain event (unlike requestPasswordReset / confirmEmail),
     * so we assert on emailPort + userRepository interactions, not on
     * ApplicationEventPublisher.
     */
    @Test
    void resendConfirmation_shouldIssueNewTokenAndSendEmail() {
        testUser.setEmailConfirmed(false);
        testUser.setConfirmationToken(null);
        testUser.setConfirmationExpiresAt(null);

        when(userRepository.findByEmail("player@test.com")).thenReturn(Optional.of(testUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthResponse response = authService.resendConfirmation("player@test.com");

        assertNotNull(response);
        assertEquals("player@test.com", response.getEmail());
        // No JWT is issued on resend — buildResponse is called with token = null.
        assertNull(response.getToken());

        // A fresh confirmation token + 24h expiry were written onto the user.
        assertNotNull(testUser.getConfirmationToken());
        assertNotNull(testUser.getConfirmationExpiresAt());
        assertTrue(testUser.getConfirmationExpiresAt().isAfter(LocalDateTime.now().plusHours(23)));

        // Persisted user carries the new token, and the email service is called
        // with the same token value (capture proves they match).
        ArgumentCaptor<String> tokenCaptor = ArgumentCaptor.forClass(String.class);
        verify(userRepository).save(testUser);
        verify(emailPort).sendConfirmationEmail(eq("player@test.com"), eq("Test"), tokenCaptor.capture());
        assertEquals(testUser.getConfirmationToken(), tokenCaptor.getValue());

        // resendConfirmation does not publish a domain event for this path.
        verifyNoInteractions(eventPublisher);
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
