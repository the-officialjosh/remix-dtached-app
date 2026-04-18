package com.dtached.auth.application.facade.validator;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.yubico.webauthn.AssertionRequest;
import com.yubico.webauthn.data.PublicKeyCredentialCreationOptions;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * In-memory store for WebAuthn ceremonies with automatic TTL eviction.
 *
 * <p>Both the "begin" flow (challenge issuance) and "finish" flow
 * (assertion / registration verification) share this store.
 *
 * <p>Two namespaces, two different payload shapes:
 * <ul>
 *   <li>Registration: keyed by {@code register:<email>}; stores the
 *       {@link PublicKeyCredentialCreationOptions} returned by
 *       {@code RelyingParty.startRegistration(...)}. Yubico re-derives the
 *       challenge from this on finish.</li>
 *   <li>Authentication: keyed by a server-issued opaque challengeId;
 *       stores the {@link AssertionRequest} returned by
 *       {@code RelyingParty.startAssertion(...)}. Yubico binds the
 *       challenge + allowed credentials + user verification policy
 *       inside that object — we never look at the raw bytes ourselves.</li>
 * </ul>
 *
 * <p>Keeping this in its own bean lets the validator be unit-tested with
 * a mock.
 */
@Component
public class WebAuthnChallengeStore {

    private static final String REGISTER_PREFIX = "register:";
    private static final String AUTH_PREFIX = "auth:";
    private static final int CHALLENGE_ID_BYTES = 32;

    private final Cache<String, Object> cache = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .maximumSize(10_000)
            .build();

    private final SecureRandom random = new SecureRandom();

    /**
     * Issue a fresh opaque challengeId used as the cache key for a
     * pending assertion ceremony. This is NOT the WebAuthn challenge
     * itself — the real challenge bytes live inside the
     * {@link AssertionRequest} we store alongside.
     */
    public String newChallengeId() {
        byte[] bytes = new byte[CHALLENGE_ID_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // ─── Registration ceremonies ────────────────────────────────────────

    public void storeRegistrationRequest(String email, RegistrationCeremony ceremony) {
        cache.put(REGISTER_PREFIX + email, ceremony);
    }

    public Optional<RegistrationCeremony> consumeRegistrationRequest(String email) {
        Object removed = cache.asMap().remove(REGISTER_PREFIX + email);
        return Optional.ofNullable(removed)
                .filter(RegistrationCeremony.class::isInstance)
                .map(RegistrationCeremony.class::cast);
    }

    // ─── Authentication ceremonies ──────────────────────────────────────

    public void storeAssertionRequest(String challengeId, AssertionRequest request) {
        cache.put(AUTH_PREFIX + challengeId, request);
    }

    public Optional<AssertionRequest> consumeAssertionRequest(String challengeId) {
        Object removed = cache.asMap().remove(AUTH_PREFIX + challengeId);
        return Optional.ofNullable(removed)
                .filter(AssertionRequest.class::isInstance)
                .map(AssertionRequest.class::cast);
    }

    /**
     * Snapshot of a pending registration ceremony: the Yubico-issued options
     * plus the internal {@code userId} the caller needs to reattach the
     * new credential to on finish.
     */
    public record RegistrationCeremony(
            PublicKeyCredentialCreationOptions options,
            Long userId
    ) {}
}
