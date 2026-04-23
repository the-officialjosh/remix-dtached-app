package com.dtached.auth.application.facade.impl;

import com.dtached.auth.application.facade.AuthCredential;
import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.AuthenticationFacade;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.PasswordCredential;
import com.dtached.auth.application.facade.TotpStepUpCredential;
import com.dtached.auth.application.facade.WebAuthnCredential;
import com.dtached.auth.application.facade.handler.AuthPipeline;
import com.dtached.auth.application.facade.handler.JwtMintingService;
import com.dtached.auth.application.facade.handler.RefreshTokenRotationService;
import com.dtached.auth.application.facade.validator.OAuthTokenVerifier;
import com.dtached.auth.domain.enums.AuthProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.token.OAuthAuthenticationToken;
import com.dtached.auth.infrastructure.token.PasswordAuthenticationToken;
import com.dtached.auth.infrastructure.token.TotpAuthenticationToken;
import com.dtached.auth.infrastructure.token.WebAuthnAuthenticationToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.port.NotificationPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Default implementation of the {@link AuthenticationFacade}.
 *
 * <p>RFC E complete: every credential type routes through Spring
 * Security's {@link AuthenticationManager}:
 * <ul>
 *   <li>{@link PasswordCredential} → {@link PasswordAuthenticationToken}
 *       → {@code PasswordAuthenticationProvider}</li>
 *   <li>{@link OAuthCredential} → {@code OAuthAuthenticationToken}
 *       → {@code OAuthAuthenticationProvider}</li>
 *   <li>{@link TotpStepUpCredential} → {@code TotpAuthenticationToken}
 *       → {@code TotpAuthenticationProvider}</li>
 *   <li>{@link WebAuthnCredential} → {@code WebAuthnAuthenticationToken}
 *       → {@code WebAuthnAuthenticationProvider}</li>
 * </ul>
 *
 * <p>Lockout counters, login tracking, and failure-side bookkeeping are
 * driven by event listeners
 * ({@code LockoutEventListener}, {@code LoginTrackingListener}) on the
 * {@code AuthenticationSuccessEvent} / {@code AuthenticationFailureBadCredentialsEvent}
 * fired by {@code ProviderManager}. The facade's only job is to mint JWTs
 * and assemble the {@link AuthResult} from the authenticated principal.
 *
 * <p>Refresh + logout are unchanged from RFC D.
 */
@Service
@Slf4j
public class DefaultAuthenticationFacade implements AuthenticationFacade {

    private static final int LOCKOUT_MINUTES = 15;

    private final UserRepository userRepository;
    private final DtachedJwtEncoder jwtEncoder;
    private final AuditService auditService;
    private final List<OAuthTokenVerifier> verifiers;
    private final JwtMintingService jwtMintingService;
    private final RefreshTokenRotationService refreshTokenRotationService;
    private final AuthPipeline authPipeline;

    /**
     * Spring-wired constructor (production). Collaborators are auto-wired from
     * the container so each has its own unit tests.
     */
    public DefaultAuthenticationFacade(
            UserRepository userRepository,
            DtachedJwtEncoder jwtEncoder,
            AuditService auditService,
            List<OAuthTokenVerifier> verifiers,
            JwtMintingService jwtMintingService,
            RefreshTokenRotationService refreshTokenRotationService,
            AuthPipeline authPipeline
    ) {
        this.userRepository = userRepository;
        this.jwtEncoder = jwtEncoder;
        this.auditService = auditService;
        this.verifiers = verifiers;
        this.jwtMintingService = jwtMintingService;
        this.refreshTokenRotationService = refreshTokenRotationService;
        this.authPipeline = authPipeline;
    }

    /**
     * Legacy constructor retained for characterization-era tests that construct
     * the facade with raw mocks (pre-W5 split). Builds the collaborators inline
     * from the same mocks so Mockito {@code verify(...)} calls on
     * {@code jwtEncoder} / {@code refreshTokenRepository} / {@code auditService}
     * / {@code notificationPort} / {@code authenticationManager} still land as
     * expected during delegation.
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
        this.userRepository = userRepository;
        this.jwtEncoder = jwtEncoder;
        this.auditService = auditService;
        this.verifiers = verifiers;
        // Build collaborators from the same mocks so Mockito verifications
        // on the raw dependencies still land during delegation.
        this.jwtMintingService = new JwtMintingService(jwtEncoder, refreshTokenRepository);
        this.refreshTokenRotationService = new RefreshTokenRotationService(
                refreshTokenRepository, auditService, notificationPort, jwtMintingService);
        this.authPipeline = new AuthPipeline(
                authenticationManager, jwtEncoder, auditService, userRepository, jwtMintingService);
    }

    @Override
    @Transactional
    public AuthResult authenticate(AuthCredential credential) {
        return switch (credential) {
            case PasswordCredential pc -> authPipeline.authenticateViaManager(
                    PasswordAuthenticationToken.unauthenticated(
                            pc.email(), pc.password(), pc.context()),
                    pc.email());
            case OAuthCredential oc -> authPipeline.authenticateViaManager(
                    OAuthAuthenticationToken.unauthenticated(
                            oc.provider(), oc.idToken(), oc.context()),
                    null);
            case TotpStepUpCredential tc -> authPipeline.authenticateViaManager(
                    TotpAuthenticationToken.unauthenticated(
                            tc.pendingAuthToken(), tc.code(), tc.context()),
                    null);
            case WebAuthnCredential wc -> authPipeline.authenticateViaManager(
                    WebAuthnAuthenticationToken.unauthenticated(
                            wc.challengeId(), wc.responseJson(), wc.context()),
                    null);
        };
    }

    // ───────────────────────── Refresh + logout ─────────────────────────

    @Override
    public AuthResult refresh(String refreshTokenStr, AuthContext context) {
        return refreshTokenRotationService.refresh(refreshTokenStr, context);
    }

    @Override
    public void logout(String refreshToken, AuthContext context) {
        refreshTokenRotationService.logout(refreshToken, context);
    }

    // ───────────────────────── OAuth account linking (#408 / #574) ──────────────────

    /**
     * Link an OAuth provider account to {@code currentUser}.
     *
     * <p>Selects the right {@link OAuthTokenVerifier} via {@code supports(provider)},
     * enriches the payload with credential-supplied names (Apple one-time payload),
     * then runs the standard link invariants (email match, sub-conflict, idempotency).
     *
     * <p>{@code provider} defaults to {@code GOOGLE} at the DTO layer for backward
     * compat with older frontends that omit the field.
     */
    @Override
    @Transactional
    public AuthResult linkOAuth(User currentUser, String idToken, OAuthProvider provider,
                                String firstName, String lastName) {
        // 1. Find the right verifier for the requested provider
        OAuthTokenVerifier verifier = verifiers.stream()
                .filter(v -> v.supports(provider))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No verifier for " + provider));

        // 2. Verify the token
        JsonNode payload;
        try {
            payload = verifier.verify(provider, idToken);
        } catch (IllegalStateException e) {
            log.warn("OAuth link: verifier unavailable for user #{}: {}", currentUser.getId(), e.getMessage());
            return new AuthResult.Failed(
                    AuthFailureReason.AUTH_METHOD_UNAVAILABLE,
                    authPipeline.reasonToMessageKey(AuthFailureReason.AUTH_METHOD_UNAVAILABLE));
        } catch (org.springframework.security.authentication.BadCredentialsException e) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_PROVIDER_TOKEN,
                    authPipeline.reasonToMessageKey(AuthFailureReason.INVALID_PROVIDER_TOKEN));
        }

        // 3. Enrich payload with credential-supplied names (Apple one-time name payload).
        //    Only overwrites when non-blank — null/blank from repeat Apple sign-ins must
        //    not clobber names the verifier may have returned.
        if (payload instanceof ObjectNode mutable) {
            if (firstName != null && !firstName.isBlank()) {
                mutable.put("given_name", firstName);
            }
            if (lastName != null && !lastName.isBlank()) {
                mutable.put("family_name", lastName);
            }
        }

        if (!payload.has("email_verified") || !payload.get("email_verified").asBoolean()) {
            return new AuthResult.Failed(
                    AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER,
                    authPipeline.reasonToMessageKey(AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER));
        }

        if (!payload.has("email") || !payload.has("sub")) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_PROVIDER_TOKEN,
                    authPipeline.reasonToMessageKey(AuthFailureReason.INVALID_PROVIDER_TOKEN));
        }

        String tokenEmail = payload.get("email").asText().toLowerCase().trim();
        String subject = payload.get("sub").asText();

        // 4a. Cross-provider guard (v1 invariant: one user = one linked OAuth provider).
        //     Triggers only when the user already has a DIFFERENT provider linked.
        //     Same-provider re-link (idempotent) still proceeds — the sub-conflict
        //     check below handles the identity confirmation for that case.
        AuthProvider existing = currentUser.getAuthProvider();
        if (existing != null
                && existing != AuthProvider.LOCAL
                && existing != mapToAuthProvider(provider)) {
            log.warn("OAuth link cross-provider rejected: user #{} has {} linked, tried to link {}",
                    currentUser.getId(), existing, provider);
            return new AuthResult.Failed(
                    AuthFailureReason.OAUTH_LINK_ANOTHER_PROVIDER_BOUND,
                    authPipeline.reasonToMessageKey(AuthFailureReason.OAUTH_LINK_ANOTHER_PROVIDER_BOUND));
        }

        // 4. Email must match the authenticated user's email (case-insensitive)
        if (!currentUser.getEmail().toLowerCase().trim().equals(tokenEmail)) {
            log.warn("OAuth link email mismatch: user #{} ({}) tried to link {} account for {}",
                    currentUser.getId(), currentUser.getEmail(), provider, tokenEmail);
            return new AuthResult.Failed(
                    AuthFailureReason.OAUTH_LINK_EMAIL_MISMATCH,
                    "auth.oauth.link.email-mismatch");
        }

        // 5. Resolve domain-level AuthProvider from the facade-level OAuthProvider
        AuthProvider authProvider = mapToAuthProvider(provider);

        // 6. Check if this subject is already bound to a different user
        Optional<User> existingOwner = userRepository.findByAuthProviderAndProviderId(
                authProvider, subject);
        if (existingOwner.isPresent() && !existingOwner.get().getId().equals(currentUser.getId())) {
            log.warn("OAuth link subject conflict: {} sub {} already linked to user #{}; rejected for user #{}",
                    provider, subject, existingOwner.get().getId(), currentUser.getId());
            return new AuthResult.Failed(
                    AuthFailureReason.OAUTH_LINK_SUBJECT_CONFLICT,
                    "auth.oauth.link.already-linked-elsewhere");
        }

        // 7. Idempotent: already linked to this same user — return success without a write
        AuthMethod method = authMethodFor(provider);
        if (existingOwner.isPresent()) {
            log.info("OAuth link: user #{} already has {} subject {} linked (idempotent)",
                    currentUser.getId(), provider, subject);
            return jwtMintingService.authenticatedResult(currentUser, method);
        }

        // 8. Happy path: write provider + subject, audit, issue fresh tokens
        currentUser.setAuthProvider(authProvider);
        currentUser.setProviderId(subject);
        userRepository.save(currentUser);

        try {
            auditService.logAction(
                    "USER",
                    currentUser.getId(),
                    "OAUTH_LINKED",
                    currentUser.getId(),
                    auditService.buildSnapshot("provider", provider.name(), "subject", subject),
                    provider.name() + " account linked to user #" + currentUser.getId());
        } catch (Exception e) {
            log.error("Failed to audit OAUTH_LINKED for user #{}", currentUser.getId(), e);
        }

        log.info("OAUTH_LINKED: user #{} ({}) linked {} subject {}", currentUser.getId(),
                currentUser.getEmail(), provider, subject);

        return jwtMintingService.authenticatedResult(currentUser, method);
    }

    /**
     * Maps a facade-level {@link OAuthProvider} to the persistence-level {@link AuthProvider}.
     * Exhaustive switch — compiler enforces coverage of every provider.
     */
    private static AuthProvider mapToAuthProvider(OAuthProvider provider) {
        return switch (provider) {
            case GOOGLE -> AuthProvider.GOOGLE;
            case APPLE -> AuthProvider.APPLE;
        };
    }

    /**
     * Maps an {@link OAuthProvider} to its corresponding {@link AuthMethod}.
     * Exhaustive switch — compiler enforces coverage of every provider.
     */
    private static AuthMethod authMethodFor(OAuthProvider provider) {
        return switch (provider) {
            case GOOGLE -> AuthMethod.OAUTH_GOOGLE;
            case APPLE -> AuthMethod.OAUTH_APPLE;
        };
    }

}
