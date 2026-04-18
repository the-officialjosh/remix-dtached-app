package com.dtached.auth.application.facade.validator;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.KeyFactory;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Produces an ES256-signed JWT for use as Apple's {@code client_secret}
 * during the authorization-code → token exchange.
 *
 * <p>The private key is parsed once at bean construction. Generated tokens
 * are cached for 4 minutes; a new token is issued only when the cached one
 * is within 60 seconds of expiry (giving a safe margin before Apple rejects
 * it). If any required property is blank the bean enters an unconfigured
 * state and {@link #generate()} throws {@link IllegalStateException}.
 */
@Component
@Slf4j
public class AppleClientSecretGenerator {

    /** JWT lifetime (Apple's max is 6 months; we keep it short for rotation). */
    private static final long TOKEN_TTL_SECONDS  = 300L; // 5 min
    /** Re-generate when fewer than this many seconds remain on the cached token. */
    private static final long CACHE_SKEW_SECONDS = 60L;
    /** Apple audience constant. */
    private static final String APPLE_AUDIENCE   = "https://appleid.apple.com";

    // ── config ───────────────────────────────────────────────────────────────

    private final String teamId;
    private final String keyId;
    private final String clientId;
    private String rawPrivateKey;

    // ── state ────────────────────────────────────────────────────────────────

    private volatile ECPrivateKey  ecPrivateKey;   // set in @PostConstruct; null if unconfigured
    private volatile boolean       configured;

    private final AtomicReference<Holder> cache = new AtomicReference<>();

    // ── inner record ─────────────────────────────────────────────────────────

    record Holder(String token, Instant expiresAt) {}

    // ── constructors ─────────────────────────────────────────────────────────

    /**
     * Primary Spring constructor — property values injected via {@code @Value}.
     */
    public AppleClientSecretGenerator(
            @Value("${app.oauth.apple.team-id:}")    String teamId,
            @Value("${app.oauth.apple.key-id:}")     String keyId,
            @Value("${app.oauth.apple.client-id:}")  String clientId,
            @Value("${app.oauth.apple.private-key:}") String rawPrivateKey
    ) {
        this.teamId       = teamId;
        this.keyId        = keyId;
        this.clientId     = clientId;
        this.rawPrivateKey = rawPrivateKey;
    }

    @PostConstruct
    void init() {
        if (isAnyBlank(teamId, keyId, clientId, rawPrivateKey)) {
            log.warn("Apple OAuth is not configured — one or more of " +
                     "[team-id, key-id, client-id, private-key] is blank. " +
                     "generate() will throw until the env vars are set.");
            this.configured = false;
            this.rawPrivateKey = null;  // clear PEM from heap even in the unconfigured branch
            return;
        }

        try {
            this.ecPrivateKey  = parsePkcs8Pem(rawPrivateKey);
            this.rawPrivateKey = null;  // clear PEM from heap after successful parse
            this.configured    = true;
            log.info("AppleClientSecretGenerator initialised (kid={})", keyId);
        } catch (Exception e) {
            log.warn("AppleClientSecretGenerator: failed to parse Apple private key — " +
                     "generate() will throw until the env var is corrected.", e);
            this.rawPrivateKey = null;  // clear PEM from heap even on parse failure
            this.configured = false;
        }
    }

    // ── public API ───────────────────────────────────────────────────────────

    /**
     * Returns a valid Apple client-secret JWT, using a cached token when
     * possible (cache TTL = 4 min; re-generated with 60 s skew margin).
     *
     * @throws IllegalStateException if Apple OAuth config is missing/invalid
     */
    public String generate() {
        if (!configured) {
            throw new IllegalStateException("Apple OAuth not configured");
        }

        Holder current = cache.get();
        Instant now    = Instant.now();

        if (current != null && current.expiresAt().isAfter(now.plusSeconds(CACHE_SKEW_SECONDS))) {
            return current.token();
        }

        return generateAndCache();
    }

    // ── package-private seam for tests ───────────────────────────────────────

    /** Clears the cache so the next {@link #generate()} call issues a fresh token. */
    void resetCacheForTesting() {
        cache.set(null);
    }

    // ── private helpers ──────────────────────────────────────────────────────

    private synchronized String generateAndCache() {
        // Double-checked: another thread may have just refreshed while we waited.
        // Re-sample Instant.now() inside the lock so iat/exp reflect sign-time, not caller snapshot.
        Holder current = cache.get();
        Instant now = Instant.now();
        if (current != null && current.expiresAt().isAfter(now.plusSeconds(CACHE_SKEW_SECONDS))) {
            return current.token();
        }

        Instant expiresAt = now.plusSeconds(TOKEN_TTL_SECONDS);
        // Cache entry expires 1 min before the JWT itself, matching the skew margin
        Instant cacheExpiresAt = expiresAt.minusSeconds(CACHE_SKEW_SECONDS);

        Algorithm algorithm = Algorithm.ECDSA256(null, ecPrivateKey);

        String token = JWT.create()
                .withKeyId(keyId)
                .withIssuer(teamId)
                .withSubject(clientId)
                .withAudience(APPLE_AUDIENCE)
                .withIssuedAt(Date.from(now))
                .withExpiresAt(Date.from(expiresAt))
                .sign(algorithm);

        cache.set(new Holder(token, cacheExpiresAt));
        log.debug("Generated new Apple client-secret JWT (kid={}, exp={})", keyId, expiresAt);
        return token;
    }

    /**
     * Parses a PKCS#8 PEM-encoded EC private key.
     *
     * <p>Handles the Railway/Docker env quirk where the env value contains
     * the two characters {@code \n} rather than an actual newline character.
     */
    private static ECPrivateKey parsePkcs8Pem(String pem) throws Exception {
        // Replace literal two-char sequence \n with a real newline (Railway env quirk)
        String normalized = pem.replace("\\n", "\n");

        // Strip PEM header/footer and all whitespace from the body
        String body = normalized
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");

        byte[] derBytes = Base64.getDecoder().decode(body);
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(derBytes);
        KeyFactory kf = KeyFactory.getInstance("EC");
        return (ECPrivateKey) kf.generatePrivate(spec);
    }

    private static boolean isAnyBlank(String... values) {
        for (String v : values) {
            if (v == null || v.isBlank()) return true;
        }
        return false;
    }
}
