package com.dtached.auth.facade.validator;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * In-memory store for WebAuthn challenges with automatic TTL eviction.
 *
 * <p>Both the "begin" flow (challenge issuance) and "finish" flow
 * (assertion verification) share this store. Keeping it in its own
 * bean means {@link WebAuthnValidator} can be unit-tested with a mock,
 * and the legacy {@code WebAuthnService} can continue using it until
 * deletion.
 *
 * <p>Keys are namespaced:
 * <ul>
 *   <li>{@code register:<email>} — registration challenges bound to a user</li>
 *   <li>{@code auth:<challenge>} — authentication challenges, unbound</li>
 * </ul>
 */
@Component
public class WebAuthnChallengeStore {

    private static final String REGISTER_PREFIX = "register:";
    private static final String AUTH_PREFIX = "auth:";
    private static final int CHALLENGE_BYTES = 32;

    private final Cache<String, ChallengeData> cache = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .maximumSize(10_000)
            .build();

    private final SecureRandom random = new SecureRandom();

    public String newChallenge() {
        byte[] bytes = new byte[CHALLENGE_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public void storeRegistrationChallenge(String email, String challenge, Long userId) {
        cache.put(REGISTER_PREFIX + email, new ChallengeData(challenge, userId));
    }

    public Optional<ChallengeData> consumeRegistrationChallenge(String email) {
        return Optional.ofNullable(cache.asMap().remove(REGISTER_PREFIX + email));
    }

    public void storeAuthenticationChallenge(String challenge) {
        cache.put(AUTH_PREFIX + challenge, new ChallengeData(challenge, null));
    }

    public Optional<ChallengeData> consumeAuthenticationChallenge(String challenge) {
        return Optional.ofNullable(cache.asMap().remove(AUTH_PREFIX + challenge));
    }

    public record ChallengeData(String challenge, Long userId) {
    }
}
