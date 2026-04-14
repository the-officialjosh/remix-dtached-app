package com.dtached.auth.spring.events;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.spring.token.PasswordAuthenticationToken;
import com.dtached.model.User;
import com.dtached.service.LoginTrackingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;

@ExtendWith(MockitoExtension.class)
class LoginTrackingListenerTest {

    @Mock private LoginTrackingService loginTrackingService;

    private LoginTrackingListener listener;
    private User user;

    @BeforeEach
    void setUp() {
        listener = new LoginTrackingListener(loginTrackingService);
        user = User.builder().id(1L).email("u@test.com").build();
    }

    private AuthenticationSuccessEvent success(Authentication auth) {
        return new AuthenticationSuccessEvent(auth);
    }

    @Test
    @DisplayName("Password success delegates to LoginTrackingService.trackLoginSession")
    void delegatesToTrackingService() {
        AuthContext ctx = new AuthContext("10.0.0.1", "curl/8", null, null);
        PasswordAuthenticationToken auth = PasswordAuthenticationToken.authenticated(
                user, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")),
                ctx, AuthMethod.PASSWORD, false);

        listener.onAuthenticationSuccess(success(auth));

        verify(loginTrackingService).trackFacadeLogin(eq(user), eq(ctx), eq(AuthMethod.PASSWORD));
    }

    @Test
    @DisplayName("Tracking service throwing does NOT propagate — login must stay successful")
    void trackingFailureDoesNotPropagate() {
        doThrow(new RuntimeException("DB blip"))
                .when(loginTrackingService).trackFacadeLogin(any(), any(), any());

        PasswordAuthenticationToken auth = PasswordAuthenticationToken.authenticated(
                user, List.of(), AuthContext.empty(), AuthMethod.PASSWORD, false);

        assertDoesNotThrow(() -> listener.onAuthenticationSuccess(success(auth)),
                "Login tracking is best-effort — a failure here must NOT "
                        + "bubble up and break the login response.");
    }

    @Test
    @DisplayName("Non-PasswordAuthenticationToken success — listener is a no-op (Phase 1 scope)")
    void nonPasswordTokenIsIgnored() {
        var other = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                "legacy@test.com", null, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));

        listener.onAuthenticationSuccess(success(other));

        verify(loginTrackingService, never()).trackFacadeLogin(any(), any(), any());
    }

    @Test
    @DisplayName("Authenticated token with a non-User principal is ignored gracefully")
    void nonUserPrincipalIgnored() {
        PasswordAuthenticationToken auth = PasswordAuthenticationToken.authenticated(
                "just-a-string", List.of(), AuthContext.empty(), AuthMethod.PASSWORD, false);

        listener.onAuthenticationSuccess(success(auth));

        verify(loginTrackingService, never()).trackFacadeLogin(any(), any(), any());
    }

    @Test
    @DisplayName("requires2fa=true success — tracking is SKIPPED (step-up pending, not a full login)")
    void stepUpSuccessIsNotTracked() {
        PasswordAuthenticationToken auth = PasswordAuthenticationToken.authenticated(
                user, List.of(), AuthContext.empty(), AuthMethod.PASSWORD, true);

        listener.onAuthenticationSuccess(success(auth));

        verify(loginTrackingService, never()).trackFacadeLogin(any(), any(), any());
    }
}
