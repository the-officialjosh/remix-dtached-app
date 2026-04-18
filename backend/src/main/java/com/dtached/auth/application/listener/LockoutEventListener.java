package com.dtached.auth.application.listener;

import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.notification.application.service.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

/**
 * Event-driven replacement for the lockout counter mutations that used to
 * live inside {@code DefaultAuthenticationFacade}.
 *
 * <p>The event listeners both use {@link Propagation#REQUIRES_NEW} so the
 * counter persists even if the outer login transaction rolls back — a
 * BadCredentialsException bubbling out of the {@code AuthenticationManager}
 * marks the surrounding @Transactional as rollback-only, and without
 * REQUIRES_NEW the attempt count would be lost.
 *
 * <p>Listens only to events carrying a {@link PasswordAuthenticationToken}
 * — OAuth / WebAuthn / TOTP have their own anti-abuse properties and will
 * get dedicated listeners in Phase 2/3 if we ever want per-mode lockout.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LockoutEventListener {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_MINUTES = 15;

    private final UserRepository userRepository;
    private final EmailService emailService;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onAuthenticationFailure(AuthenticationFailureBadCredentialsEvent event) {
        Authentication auth = event.getAuthentication();
        if (!(auth instanceof PasswordAuthenticationToken)) {
            return;
        }
        String email = normalise(String.valueOf(auth.getPrincipal()));
        if (email == null || email.isBlank()) {
            return;
        }

        Optional<User> maybeUser = userRepository.findByEmail(email);
        if (maybeUser.isEmpty()) {
            return;
        }
        User user = maybeUser.get();
        int attempts = (user.getFailedLoginAttempts() != null
                ? user.getFailedLoginAttempts() : 0) + 1;
        user.setFailedLoginAttempts(attempts);

        if (attempts >= MAX_FAILED_ATTEMPTS) {
            LocalDateTime lockUntil = LocalDateTime.now().plusMinutes(LOCKOUT_MINUTES);
            user.setLockedUntil(lockUntil);
            userRepository.save(user);
            log.warn("ACCOUNT LOCKED: {} after {} failed attempts", user.getEmail(), attempts);
            if (mailEnabled) {
                try {
                    emailService.sendAccountLockedEmail(
                            user.getEmail(), user.getFirstName(), LOCKOUT_MINUTES);
                } catch (Exception e) {
                    log.error("Failed to send lockout email to {}", user.getEmail(), e);
                }
            }
            return;
        }
        userRepository.save(user);
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onAuthenticationSuccess(AuthenticationSuccessEvent event) {
        Authentication auth = event.getAuthentication();
        if (!(auth instanceof PasswordAuthenticationToken)) {
            return;
        }
        Object principal = auth.getPrincipal();
        String email = null;
        if (principal instanceof User user && user.getEmail() != null) {
            email = user.getEmail();
        }
        if (email == null) {
            return;
        }
        Optional<User> maybeUser = userRepository.findByEmail(normalise(email));
        if (maybeUser.isEmpty()) {
            return;
        }
        User user = maybeUser.get();
        boolean needsReset = (user.getFailedLoginAttempts() != null
                && user.getFailedLoginAttempts() > 0)
                || user.getLockedUntil() != null;
        if (!needsReset) {
            return;
        }
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        userRepository.save(user);
    }

    private static String normalise(String email) {
        return email == null ? null : email.toLowerCase(Locale.ROOT).trim();
    }
}
