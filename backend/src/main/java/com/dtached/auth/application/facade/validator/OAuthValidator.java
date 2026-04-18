package com.dtached.auth.application.facade.validator;

import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.CredentialValidator;
import com.dtached.auth.application.facade.OAuthCredential;
import com.dtached.auth.application.facade.OAuthProvider;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.shared.util.TagGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Verifies {@link OAuthCredential} — provider token + find-or-create user.
 *
 * <p>Mirrors the find/link/create flow the legacy {@code OAuthService}
 * exposed — but token verification has been extracted behind
 * {@link OAuthTokenVerifier} so the validator itself is easy to unit
 * test with JSON fixtures.
 *
 * <p>Marked {@link Transactional} because the find-or-create path may
 * persist new users or link provider ids onto existing accounts. The
 * facade's outer transaction will enlist on the same one.
 *
 * <p>All registered {@link OAuthTokenVerifier} beans are injected as a list.
 * Each verifier declares which provider it handles via {@link OAuthTokenVerifier#supports}.
 * The validator selects the first matching verifier and delegates. Adding a new provider
 * requires only a new verifier bean — no changes to this class.
 */
@Component
@Slf4j
public class OAuthValidator implements CredentialValidator<OAuthCredential> {

    private final UserRepository userRepository;
    private final List<OAuthTokenVerifier> verifiers;

    @Autowired
    public OAuthValidator(UserRepository userRepository, List<OAuthTokenVerifier> verifiers) {
        this.userRepository = userRepository;
        this.verifiers = verifiers;
    }

    @Override
    public Class<OAuthCredential> supports() {
        return OAuthCredential.class;
    }

    @Override
    @Transactional
    public CredentialValidator.ValidationOutcome validate(OAuthCredential credential) {
        if (credential.idToken() == null || credential.idToken().isBlank()) {
            return new ValidationOutcome.Rejected(AuthFailureReason.MALFORMED_REQUEST);
        }

        JsonNode payload;
        try {
            payload = verifyWithMatchingVerifier(credential.provider(), credential.idToken());
        } catch (IllegalStateException e) {
            log.warn("OAuth verification unavailable: {}", e.getMessage());
            return new ValidationOutcome.Rejected(AuthFailureReason.AUTH_METHOD_UNAVAILABLE);
        } catch (BadCredentialsException e) {
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_PROVIDER_TOKEN);
        }

        // Enrich payload with Apple's one-time name fields when the credential supplies them.
        // Only overwrites when the credential has non-blank values — null/blank names from
        // repeat Apple sign-ins must not clobber anything the verifier returned.
        if (payload instanceof ObjectNode mutable) {
            if (credential.firstName() != null && !credential.firstName().isBlank()) {
                mutable.put("given_name", credential.firstName());
            }
            if (credential.lastName() != null && !credential.lastName().isBlank()) {
                mutable.put("family_name", credential.lastName());
            }
        }

        if (!payload.has("email") || !payload.has("sub")) {
            return new ValidationOutcome.Rejected(AuthFailureReason.INVALID_PROVIDER_TOKEN);
        }

        boolean emailVerified = payload.has("email_verified") && payload.get("email_verified").asBoolean();
        if (!emailVerified) {
            return new ValidationOutcome.Rejected(AuthFailureReason.EMAIL_NOT_VERIFIED_BY_PROVIDER);
        }

        String email = payload.get("email").asText();
        String providerId = payload.get("sub").asText();
        String firstName = payload.has("given_name") ? payload.get("given_name").asText() : "";
        String lastName = payload.has("family_name") ? payload.get("family_name").asText() : "";
        String photoUrl = payload.has("picture") ? payload.get("picture").asText() : null;
        AuthProvider providerEnum = mapProvider(credential);

        return findOrCreate(email, providerId, firstName, lastName, photoUrl, providerEnum)
                .map(u -> (CredentialValidator.ValidationOutcome)
                        new ValidationOutcome.Verified(u, authMethodFor(credential.provider()), false))
                // #410: carry the targeted email so the facade can enrich the AUTH_FAILED audit row.
                .orElse(new ValidationOutcome.Rejected(AuthFailureReason.ACCOUNT_LINK_REQUIRED, email));
    }

    /**
     * Selects the first registered {@link OAuthTokenVerifier} that declares
     * support for {@code provider} and delegates verification to it.
     *
     * @throws IllegalStateException if no verifier is registered for the provider
     */
    private JsonNode verifyWithMatchingVerifier(OAuthProvider provider, String idToken) {
        OAuthTokenVerifier verifier = verifiers.stream()
                .filter(v -> v.supports(provider))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No verifier registered for " + provider));
        return verifier.verify(provider, idToken);
    }

    private AuthProvider mapProvider(OAuthCredential credential) {
        return switch (credential.provider()) {
            case GOOGLE -> AuthProvider.GOOGLE;
            case APPLE -> AuthProvider.APPLE;
        };
    }

    /**
     * Maps an {@link OAuthProvider} to its corresponding {@link AuthMethod}.
     * Exhaustive switch — no default — so the compiler enforces coverage of
     * every provider at compile time.
     */
    private static AuthMethod authMethodFor(OAuthProvider provider) {
        return switch (provider) {
            case GOOGLE -> AuthMethod.OAUTH_GOOGLE;
            case APPLE -> AuthMethod.OAUTH_APPLE;
        };
    }

    private Optional<User> findOrCreate(String email, String providerId, String firstName,
                                        String lastName, String photoUrl, AuthProvider provider) {
        Optional<User> existingSocial = userRepository.findByAuthProviderAndProviderId(provider, providerId);
        if (existingSocial.isPresent()) {
            User user = existingSocial.get();
            if (photoUrl != null && !photoUrl.equals(user.getPhotoUrl())) {
                user.setPhotoUrl(photoUrl);
                userRepository.save(user);
            }
            return Optional.of(user);
        }

        Optional<User> existingByEmail = userRepository.findByEmail(email.toLowerCase());
        if (existingByEmail.isPresent()) {
            // #214: refuse silent link. The user must log in with their existing
            // credentials and explicitly link Google from account settings.
            log.warn("Refused silent OAuth link: email {} already belongs to user #{} without {} provider",
                    email, existingByEmail.get().getId(), provider);
            return Optional.empty();
        }

        User newUser = User.builder()
                .email(email.toLowerCase())
                .firstName(firstName)
                .lastName(lastName)
                .photoUrl(photoUrl)
                .authProvider(provider)
                .providerId(providerId)
                .emailConfirmed(true)
                .userTag(TagGenerator.generate())
                .build();

        newUser = userRepository.save(newUser);
        log.info("NEW SOCIAL USER via {}: {} (userId={})", provider, email, newUser.getId());
        return Optional.of(newUser);
    }
}
