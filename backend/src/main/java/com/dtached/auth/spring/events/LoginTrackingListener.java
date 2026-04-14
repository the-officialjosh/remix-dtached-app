package com.dtached.auth.spring.events;

import com.dtached.auth.facade.AuthContext;
import com.dtached.auth.facade.AuthMethod;
import com.dtached.auth.spring.token.PasswordAuthenticationToken;
import com.dtached.model.User;
import com.dtached.service.LoginTrackingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * {@link AuthenticationSuccessEvent} listener that calls the existing
 * {@link LoginTrackingService}. Replaces the facade's
 * {@code trackLoginSession(...)} helper from RFC D.
 *
 * <p>Contract:
 * <ul>
 *   <li>Only handles {@link PasswordAuthenticationToken} for Phase 1.
 *       Phase 2/3 will expand the scope for the other credential types.</li>
 *   <li>Skips step-up results ({@code requiresSecondFactor=true}) — the
 *       user hasn't actually finished logging in, the full-session login
 *       event fires after TOTP passes.</li>
 *   <li>Wraps the delegate call in try/catch — a tracking-service failure
 *       MUST NOT break the login response.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LoginTrackingListener {

    private final LoginTrackingService loginTrackingService;

    @EventListener
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        Authentication auth = event.getAuthentication();
        if (!(auth instanceof PasswordAuthenticationToken passwordToken)) {
            return;
        }
        if (passwordToken.isRequiresSecondFactor()) {
            // Step-up pending — this is a half-login, wait for TOTP success.
            return;
        }
        Object principal = passwordToken.getPrincipal();
        if (!(principal instanceof User user)) {
            return;
        }
        AuthContext context = passwordToken.getAuthContext() != null
                ? passwordToken.getAuthContext() : AuthContext.empty();
        AuthMethod method = passwordToken.getAuthMethod() != null
                ? passwordToken.getAuthMethod() : AuthMethod.PASSWORD;

        try {
            loginTrackingService.trackFacadeLogin(user, context, method);
        } catch (Exception e) {
            // Tracking is best-effort; a DB blip here must NOT break the login.
            log.error("Failed to track login session for {}", user.getEmail(), e);
        }
    }
}
