package com.dtached.auth.application.facade.handler;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.application.facade.validator.OAuthTokenVerifier;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.auth.infrastructure.token.OAuthAuthenticationToken;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Handles the two OAuth-related entry points. Extracted from
 * {@code DefaultAuthenticationFacade} (W5, #680).
 *
 * <p>Owns two flows:
 * <ol>
 *   <li>{@link #authenticate(OAuthCredential)} — the "sign in with Google / Apple"
 *       login path. Delegates to {@link AuthPipeline} once the
 *       {@link OAuthAuthenticationToken} is built.</li>
 *   <li>{@link #linkOAuth(User, String, OAuthProvider, String, String)} —
 *       the "link an OAuth provider to my existing account" flow. Runs the
 *       full invariant matrix (email match, subject conflict, cross-provider
 *       guard, Apple one-time name enrichment) inline — no Spring
 *       {@code AuthenticationManager} round-trip because the user is
 *       already authenticated and we are mutating THEIR record.</li>
 * </ol>
 *
 * <p>Keeping both in one class is deliberate — they share the verifier
 * lookup and the {@link OAuthProvider}→{@link AuthMethod}/{@link AuthProvider}
 * mapping. Splitting them would duplicate that glue.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OAuthAuthHandler {

    private final AuthPipeline authPipeline;
    private final JwtMintingService jwtMintingService;
    private final UserRepository userRepository;
    private final AuditService auditService;
    private final List<OAuthTokenVerifier> verifiers;

    /**
     * Login-with-OAuth path. Defers the whole pipeline (verifier selection,
     * token validation, principal loading, 2FA step-up) to the underlying
     * {@code OAuthAuthenticationProvider} via Spring Security's
     * {@code AuthenticationManager}.
     */
    public AuthResult authenticate(OAuthCredential credential) {
        return authPipeline.authenticateViaManager(
                OAuthAuthenticationToken.unauthenticated(
                        credential.provider(), credential.idToken(), credential.context()),
                null);
    }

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
        } catch (BadCredentialsException e) {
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
