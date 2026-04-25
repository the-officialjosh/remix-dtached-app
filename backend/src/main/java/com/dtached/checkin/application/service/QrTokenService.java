package com.dtached.checkin.application.service;

import com.dtached.checkin.domain.entity.QrSigningSecret;
import com.dtached.checkin.domain.entity.QrSigningSecretStatus;
import com.dtached.checkin.infrastructure.repository.QrSigningSecretRepository;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Signs and verifies QR check-in tokens (issue #779 H.1, rotation in #795 H.2).
 *
 * <p>Two token formats are accepted:
 * <pre>
 *   legacy:     {qrId}.{exp}.{sig}                 -- env-var fallback secret only
 *   rotational: {label}.{qrId}.{exp}.{sig}         -- DB-backed secret identified by label
 * </pre>
 * New tokens minted after a secret has been seeded in {@code qr_signing_secret}
 * always use the rotational format. Legacy tokens remain verifiable via the
 * {@code APP_QR_SIGNING_SECRET} / {@code app.qr-signing-secret} env-var fallback
 * so dev and in-flight tokens don't break during deploy.
 *
 * <p>The ACTIVE DB secret is cached in-memory with a 5-minute TTL to avoid
 * a repo hit on every sign — rotation becomes visible within that window.
 */
@Service
@Slf4j
public class QrTokenService {

    private static final String MAC_ALGO = "HmacSHA256";
    private static final String SEPARATOR = ".";
    private static final long ACTIVE_CACHE_TTL_MILLIS = 5L * 60_000L;

    private final String fallbackSecret;
    private final QrSigningSecretRepository secretRepository;
    private final TamperDetectionLogger tamperDetectionLogger;

    private final AtomicReference<CachedSecret> activeCache = new AtomicReference<>();

    @Autowired
    public QrTokenService(@Value("${app.qr-signing-secret:}") String fallbackSecret,
                          @Autowired(required = false) QrSigningSecretRepository secretRepository,
                          @Autowired(required = false) TamperDetectionLogger tamperDetectionLogger) {
        this.fallbackSecret = fallbackSecret;
        this.secretRepository = secretRepository;
        this.tamperDetectionLogger = tamperDetectionLogger;
    }

    /** Convenience constructor for unit tests that don't need rotation or logging. */
    public QrTokenService(String fallbackSecret) {
        this(fallbackSecret, null, null);
    }

    @PostConstruct
    void validate() {
        if (fallbackSecret == null || fallbackSecret.isBlank()) {
            log.warn("app.qr-signing-secret is not set; legacy 3-segment tokens will "
                    + "use an ephemeral per-JVM secret. Configure APP_QR_SIGNING_SECRET "
                    + "for prod.");
        }
    }

    /** Encode a token for the given qr row id + absolute expiry (epoch seconds). */
    public String sign(long qrId, long expiresAtEpochSeconds) {
        Optional<ActiveSecret> active = loadActive();
        if (active.isPresent()) {
            ActiveSecret a = active.get();
            String payload = a.label() + SEPARATOR + qrId + SEPARATOR + expiresAtEpochSeconds;
            byte[] sig = hmac(a.secret(), payload);
            return payload + SEPARATOR + base64UrlEncode(sig);
        }
        // Fallback: legacy 3-segment format.
        String payload = qrId + SEPARATOR + expiresAtEpochSeconds;
        byte[] sig = hmac(effectiveFallbackSecret(), payload);
        return payload + SEPARATOR + base64UrlEncode(sig);
    }

    /**
     * Verify a token. Returns the decoded claims, or throws
     * {@link InvalidTokenException} if the signature is bad, the format is
     * malformed, the referenced secret is revoked, or the token is expired.
     */
    public TokenClaims verify(String token, long nowEpochSeconds) {
        if (token == null || token.isBlank()) {
            throw new InvalidTokenException("token is blank");
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length == 3) {
            return verifyLegacy(parts, nowEpochSeconds);
        }
        if (parts.length == 4) {
            return verifyRotational(parts, nowEpochSeconds);
        }
        throw new InvalidTokenException("token must have 3 or 4 segments");
    }

    private TokenClaims verifyLegacy(String[] parts, long nowEpochSeconds) {
        long qrId;
        long exp;
        try {
            qrId = Long.parseLong(parts[0]);
            exp = Long.parseLong(parts[1]);
        } catch (NumberFormatException e) {
            throw new InvalidTokenException("token id/exp not numeric");
        }
        byte[] expected = hmac(effectiveFallbackSecret(), parts[0] + SEPARATOR + parts[1]);
        byte[] provided = decodeSignature(parts[2]);
        if (!MessageDigest.isEqual(expected, provided)) {
            if (tamperDetectionLogger != null) {
                tamperDetectionLogger.logFailure(null, qrId);
            }
            throw new InvalidTokenException("signature mismatch");
        }
        if (exp < nowEpochSeconds) {
            throw new InvalidTokenException("token expired");
        }
        return new TokenClaims(qrId, exp);
    }

    private TokenClaims verifyRotational(String[] parts, long nowEpochSeconds) {
        String label = parts[0];
        long qrId;
        long exp;
        try {
            qrId = Long.parseLong(parts[1]);
            exp = Long.parseLong(parts[2]);
        } catch (NumberFormatException e) {
            throw new InvalidTokenException("token id/exp not numeric");
        }
        if (secretRepository == null) {
            // No DB wiring — treat rotational tokens as invalid rather than
            // silently falling back to a different secret.
            if (tamperDetectionLogger != null) {
                tamperDetectionLogger.logFailure(label, qrId);
            }
            throw new InvalidTokenException("signature mismatch");
        }
        QrSigningSecret secret = secretRepository.findByLabel(label)
                .orElseThrow(() -> {
                    if (tamperDetectionLogger != null) {
                        tamperDetectionLogger.logFailure(label, qrId);
                    }
                    return new InvalidTokenException("signature mismatch");
                });
        if (secret.getStatus() == QrSigningSecretStatus.REVOKED) {
            if (tamperDetectionLogger != null) {
                tamperDetectionLogger.logFailure(label, qrId);
            }
            throw new InvalidTokenException("signature mismatch");
        }
        byte[] expected = hmac(secret.getSecretValue(),
                label + SEPARATOR + parts[1] + SEPARATOR + parts[2]);
        byte[] provided = decodeSignature(parts[3]);
        if (!MessageDigest.isEqual(expected, provided)) {
            if (tamperDetectionLogger != null) {
                tamperDetectionLogger.logFailure(label, qrId);
            }
            throw new InvalidTokenException("signature mismatch");
        }
        if (exp < nowEpochSeconds) {
            throw new InvalidTokenException("token expired");
        }
        return new TokenClaims(qrId, exp);
    }

    private byte[] decodeSignature(String b64) {
        try {
            return Base64.getUrlDecoder().decode(b64);
        } catch (IllegalArgumentException e) {
            throw new InvalidTokenException("signature not valid base64url");
        }
    }

    private byte[] hmac(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance(MAC_ALGO);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), MAC_ALGO));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private Optional<ActiveSecret> loadActive() {
        if (secretRepository == null) {
            return Optional.empty();
        }
        CachedSecret cached = activeCache.get();
        long now = System.currentTimeMillis();
        if (cached != null && (now - cached.loadedAtMillis()) < ACTIVE_CACHE_TTL_MILLIS) {
            return Optional.of(new ActiveSecret(cached.label(), cached.secret()));
        }
        Optional<QrSigningSecret> found = secretRepository.findByStatus(QrSigningSecretStatus.ACTIVE);
        if (found.isEmpty()) {
            activeCache.set(null);
            return Optional.empty();
        }
        QrSigningSecret s = found.get();
        activeCache.set(new CachedSecret(s.getLabel(), s.getSecretValue(), now));
        return Optional.of(new ActiveSecret(s.getLabel(), s.getSecretValue()));
    }

    private String effectiveFallbackSecret() {
        return (fallbackSecret == null || fallbackSecret.isBlank()) ? DEV_SECRET : fallbackSecret;
    }

    private static String base64UrlEncode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // Ephemeral dev secret — one random value per JVM boot.
    private static final String DEV_SECRET;
    static {
        byte[] buf = new byte[32];
        new SecureRandom().nextBytes(buf);
        DEV_SECRET = Base64.getEncoder().encodeToString(buf);
    }

    public record TokenClaims(long qrId, long expiresAtEpochSeconds) {}

    private record ActiveSecret(String label, String secret) {}

    private record CachedSecret(String label, String secret, long loadedAtMillis) {}

    public static class InvalidTokenException extends RuntimeException {
        public InvalidTokenException(String message) {
            super(message);
        }
    }
}
