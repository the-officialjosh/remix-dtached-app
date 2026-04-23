package com.dtached.auth.application.facade.impl;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthCredential;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.AuthenticationFacade;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.application.facade.handler.AuthPipeline;
import com.dtached.auth.application.facade.handler.JwtMintingService;
import com.dtached.auth.application.facade.handler.OAuthAuthHandler;
import com.dtached.auth.application.facade.handler.PasswordAuthHandler;
import com.dtached.auth.application.facade.handler.RefreshTokenRotationService;
import com.dtached.auth.application.facade.handler.TotpStepUpHandler;
import com.dtached.auth.application.facade.handler.WebAuthnAuthHandler;
import com.dtached.auth.application.facade.validator.OAuthTokenVerifier;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.notification.port.NotificationPort;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Default implementation of the {@link AuthenticationFacade}.
 *
 * <p>Post-W5 split (#680): this facade is a thin router. The heavy lifting
 * lives in focused collaborators under
 * {@code com.dtached.auth.application.facade.handler}:
 *
 * <ul>
 *   <li>{@link PasswordAuthHandler} — password credential path</li>
 *   <li>{@link OAuthAuthHandler} — OAuth login path + {@code linkOAuth}</li>
 *   <li>{@link TotpStepUpHandler} — TOTP step-up credential path</li>
 *   <li>{@link WebAuthnAuthHandler} — WebAuthn credential path</li>
 *   <li>{@link AuthPipeline} — cross-credential flow (manager call, exception
 *       mapping, audit, 2FA step-up, success delegation to minting)</li>
 *   <li>{@link JwtMintingService} — access + refresh-token minting and
 *       {@link com.dtached.auth.api.response.AuthResponse} assembly</li>
 *   <li>{@link RefreshTokenRotationService} — refresh rotation + replay
 *       detection + logout</li>
 * </ul>
 *
 * <p>Every credential type routes through Spring Security's
 * {@link AuthenticationManager} via the pipeline. Lockout counters, login
 * tracking, and failure-side bookkeeping are driven by event listeners
 * ({@code LockoutEventListener}, {@code LoginTrackingListener}) on the
 * {@code AuthenticationSuccessEvent} /
 * {@code AuthenticationFailureBadCredentialsEvent} fired by
 * {@code ProviderManager}.
 */
@Service
public class DefaultAuthenticationFacade implements AuthenticationFacade {

    private final PasswordAuthHandler passwordAuthHandler;
    private final OAuthAuthHandler oAuthAuthHandler;
    private final TotpStepUpHandler totpStepUpHandler;
    private final WebAuthnAuthHandler webAuthnAuthHandler;
    private final RefreshTokenRotationService refreshTokenRotationService;

    /**
     * Spring-wired constructor (production). Collaborators are auto-wired
     * from the container so each has its own unit tests.
     */
    @Autowired
    public DefaultAuthenticationFacade(
            PasswordAuthHandler passwordAuthHandler,
            OAuthAuthHandler oAuthAuthHandler,
            TotpStepUpHandler totpStepUpHandler,
            WebAuthnAuthHandler webAuthnAuthHandler,
            RefreshTokenRotationService refreshTokenRotationService
    ) {
        this.passwordAuthHandler = passwordAuthHandler;
        this.oAuthAuthHandler = oAuthAuthHandler;
        this.totpStepUpHandler = totpStepUpHandler;
        this.webAuthnAuthHandler = webAuthnAuthHandler;
        this.refreshTokenRotationService = refreshTokenRotationService;
    }

    /**
     * Legacy constructor retained for W0 characterization-era tests that
     * construct the facade with raw mocks (pre-W5 split). Builds the
     * handler collaborators inline from the same mocks so Mockito
     * {@code verify(...)} calls on the raw dependencies (e.g. {@code jwtEncoder},
     * {@code refreshTokenRepository}, {@code auditService}, {@code notificationPort},
     * {@code authenticationManager}) still land during delegation.
     *
     * <p>Production code wires through the primary Spring constructor above.
     */
    public DefaultAuthenticationFacade(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            AuthenticationManager authenticationManager,
            DtachedJwtEncoder jwtEncoder,
            AuditService auditService,
            List<OAuthTokenVerifier> verifiers,
            NotificationPort notificationPort
    ) {
        JwtMintingService jwtMintingService =
                new JwtMintingService(jwtEncoder, refreshTokenRepository);
        AuthPipeline authPipeline = new AuthPipeline(
                authenticationManager, jwtEncoder, auditService, userRepository, jwtMintingService);
        this.passwordAuthHandler = new PasswordAuthHandler(authPipeline);
        this.oAuthAuthHandler = new OAuthAuthHandler(
                authPipeline, jwtMintingService, userRepository, auditService, verifiers);
        this.totpStepUpHandler = new TotpStepUpHandler(authPipeline);
        this.webAuthnAuthHandler = new WebAuthnAuthHandler(authPipeline);
        this.refreshTokenRotationService = new RefreshTokenRotationService(
                refreshTokenRepository, auditService, notificationPort, jwtMintingService);
    }

    @Override
    @Transactional
    public AuthResult authenticate(AuthCredential credential) {
        return switch (credential) {
            case PasswordCredential pc -> passwordAuthHandler.authenticate(pc);
            case OAuthCredential oc -> oAuthAuthHandler.authenticate(oc);
            case TotpStepUpCredential tc -> totpStepUpHandler.authenticate(tc);
            case WebAuthnCredential wc -> webAuthnAuthHandler.authenticate(wc);
        };
    }

    @Override
    public AuthResult refresh(String refreshTokenStr, AuthContext context) {
        return refreshTokenRotationService.refresh(refreshTokenStr, context);
    }

    @Override
    public void logout(String refreshToken, AuthContext context) {
        refreshTokenRotationService.logout(refreshToken, context);
    }

    @Override
    public AuthResult linkOAuth(User currentUser, String idToken, OAuthProvider provider,
                                String firstName, String lastName) {
        return oAuthAuthHandler.linkOAuth(currentUser, idToken, provider, firstName, lastName);
    }
}
