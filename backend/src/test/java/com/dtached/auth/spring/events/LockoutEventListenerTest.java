package com.dtached.auth.application.listener;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.notification.application.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link LockoutEventListener} — the event-driven replacement
 * for the lockout mutations that used to live in
 * {@code DefaultAuthenticationFacade.engageLockoutAfterFailure}/{@code
 * resetFailedAttempts}.
 */
@ExtendWith(MockitoExtension.class)
class LockoutEventListenerTest {

    @Mock private UserRepository userRepository;
    @Mock private EmailService emailService;

    private LockoutEventListener listener;

    @BeforeEach
    void setUp() {
        listener = new LockoutEventListener(userRepository, emailService);
        // mailEnabled is @Value-injected — default false in tests; set via reflection
        setMailEnabled(false);
    }

    private void setMailEnabled(boolean enabled) {
        try {
            var field = LockoutEventListener.class.getDeclaredField("mailEnabled");
            field.setAccessible(true);
            field.set(listener, enabled);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private AuthenticationFailureBadCredentialsEvent failureEvent(Authentication auth) {
        return new AuthenticationFailureBadCredentialsEvent(
                auth, new BadCredentialsException("bad"));
    }

    private AuthenticationSuccessEvent successEvent(Authentication auth) {
        return new AuthenticationSuccessEvent(auth);
    }

    private User freshUser() {
        return User.builder()
                .id(1L)
                .email("u@test.com")
                .failedLoginAttempts(0)
                .build();
    }

    // ───────────────────────── failure branch ─────────────────────────

    @Test
    @DisplayName("Failure on PasswordAuthenticationToken increments failedLoginAttempts")
    void passwordFailureIncrementsCounter() {
        User u = freshUser();
        u.setFailedLoginAttempts(2);
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));

        listener.onAuthenticationFailure(failureEvent(
                PasswordAuthenticationToken.unauthenticated("u@test.com", "wrong", AuthContext.empty())));

        assertEquals(3, u.getFailedLoginAttempts());
        verify(userRepository).save(u);
    }

    @Test
    @DisplayName("5th failure sets lockedUntil to ~15 minutes from now")
    void fifthFailureLocksAccount() {
        User u = freshUser();
        u.setFailedLoginAttempts(4);
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));

        listener.onAuthenticationFailure(failureEvent(
                PasswordAuthenticationToken.unauthenticated("u@test.com", "wrong", AuthContext.empty())));

        assertEquals(5, u.getFailedLoginAttempts());
        assertNotNull(u.getLockedUntil());
        LocalDateTime expected = LocalDateTime.now().plusMinutes(15);
        assertTrue(u.getLockedUntil().isAfter(LocalDateTime.now()));
        assertTrue(u.getLockedUntil().isBefore(expected.plusSeconds(5)));
    }

    @Test
    @DisplayName("mailEnabled=true — lockout email sent on account lock")
    void lockoutTriggersLockEmail() {
        setMailEnabled(true);
        User u = freshUser();
        u.setFailedLoginAttempts(4);
        u.setFirstName("Alex");
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));

        listener.onAuthenticationFailure(failureEvent(
                PasswordAuthenticationToken.unauthenticated("u@test.com", "wrong", AuthContext.empty())));

        verify(emailService).sendAccountLockedEmail("u@test.com", "Alex", 15);
    }

    @Test
    @DisplayName("Email send throwing does NOT propagate")
    void emailFailureDoesNotBreakLockout() {
        setMailEnabled(true);
        User u = freshUser();
        u.setFailedLoginAttempts(4);
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));
        org.mockito.Mockito.doThrow(new RuntimeException("Postmark down"))
                .when(emailService).sendAccountLockedEmail(anyString(), any(), anyInt());

        assertDoesNotThrow(() -> listener.onAuthenticationFailure(failureEvent(
                PasswordAuthenticationToken.unauthenticated("u@test.com", "wrong", AuthContext.empty()))));
        assertNotNull(u.getLockedUntil(),
                "Lockout state must still be set even if email fails.");
    }

    @Test
    @DisplayName("Unknown email — no save, no throw")
    void unknownEmailNoop() {
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> listener.onAuthenticationFailure(failureEvent(
                PasswordAuthenticationToken.unauthenticated("ghost@test.com", "wrong", AuthContext.empty()))));
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Failure on non-PasswordAuthenticationToken — listener does nothing")
    void nonPasswordTokenIsIgnored() {
        // OAuth / WebAuthn failures will get their own listeners in Phase 2/3.
        // For Phase 1, lockout only applies to password failures.
        var other = new UsernamePasswordAuthenticationToken(
                "u@test.com", "pw", List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));

        listener.onAuthenticationFailure(failureEvent(other));

        verify(userRepository, never()).findByEmail(anyString());
        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Blank / null email in token — no lookup attempted")
    void blankEmailSkipsLookup() {
        listener.onAuthenticationFailure(failureEvent(
                PasswordAuthenticationToken.unauthenticated("", "pw", AuthContext.empty())));

        verify(userRepository, never()).findByEmail(anyString());
    }

    // ───────────────────────── success branch ─────────────────────────

    @Test
    @DisplayName("Success on PasswordAuthenticationToken resets counter + clears lock")
    void successResetsCounterAndClearsLock() {
        User u = freshUser();
        u.setFailedLoginAttempts(3);
        u.setLockedUntil(LocalDateTime.now().minusMinutes(1));
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));

        var authed = PasswordAuthenticationToken.authenticated(
                u, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")),
                AuthContext.empty(),
                com.dtached.auth.application.facade.AuthMethod.PASSWORD, false);

        listener.onAuthenticationSuccess(successEvent(authed));

        assertEquals(0, u.getFailedLoginAttempts());
        assertNull(u.getLockedUntil());
        verify(userRepository).save(u);
    }

    @Test
    @DisplayName("Success when counters already zero — no save (avoid pointless write)")
    void successSkipsSaveWhenCountersAlreadyZero() {
        User u = freshUser();
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));

        var authed = PasswordAuthenticationToken.authenticated(
                u, List.of(), AuthContext.empty(),
                com.dtached.auth.application.facade.AuthMethod.PASSWORD, false);

        listener.onAuthenticationSuccess(successEvent(authed));

        verify(userRepository, never()).save(any());
    }

    @Test
    @DisplayName("Success on non-password token is ignored (Phase 2/3 expands)")
    void nonPasswordSuccessIgnored() {
        User u = freshUser();
        var other = new UsernamePasswordAuthenticationToken(
                "u@test.com", null, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));

        listener.onAuthenticationSuccess(successEvent(other));

        verify(userRepository, never()).findByEmail(anyString());
    }

    @Test
    @DisplayName("ArgumentCaptor check: User sent for save has correct mutations")
    void capturedSaveCarriesUpdatedState() {
        User u = freshUser();
        u.setFailedLoginAttempts(1);
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(u));

        listener.onAuthenticationFailure(failureEvent(
                PasswordAuthenticationToken.unauthenticated("u@test.com", "wrong", AuthContext.empty())));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertEquals(2, captor.getValue().getFailedLoginAttempts());
    }
}
