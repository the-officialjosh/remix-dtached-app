package com.dtached.auth.application.listener;

import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.infrastructure.token.FacadeAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.application.service.LoginTrackingService;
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
 *   <li>Handles any {@link FacadeAuthenticationToken} — Password, OAuth,
 *       TOTP, and WebAuthn all route through the same
 *       {@code AuthenticationManager} pipeline and emit success events the
 *       marker interface unifies.</li>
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
        if (!(auth instanceof FacadeAuthenticationToken facadeToken)) {
            return;
        }
        if (facadeToken.isRequiresSecondFactor()) {
            // Step-up pending — this is a half-login, wait for TOTP success.
            return;
        }
        Object principal = auth.getPrincipal();
        if (!(principal instanceof User user)) {
            return;
        }
        AuthContext context = facadeToken.getAuthContext() != null
                ? facadeToken.getAuthContext() : AuthContext.empty();
        AuthMethod method = facadeToken.getAuthMethod();
        if (method == null) {
            // CredentialValidator.Verified enforces non-null method at construction,
            // so reaching here means a provider built a FacadeAuthenticationToken
            // without the marker — programming error. Skip rather than mislabel the
            // audit row with a PASSWORD default.
            log.error("FacadeAuthenticationToken with null authMethod for {}; skipping login tracking",
                    user.getEmail());
            return;
        }

        try {
            loginTrackingService.trackFacadeLogin(user, context, method);
        } catch (Exception e) {
            // Tracking is best-effort; a DB blip here must NOT break the login.
            log.error("Failed to track login session for {}", user.getEmail(), e);
        }
    }
}
