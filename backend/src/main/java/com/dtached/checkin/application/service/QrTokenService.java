package com.dtached.checkin.application.service;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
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

/**
 * Signs and verifies QR check-in tokens (issue #779 H.1).
 *
 * <p>Token format (base64url-encoded, no padding):
 * <pre>
 *   {qrId}.{expiresAtEpochSeconds}.{hmacSha256(qrId|expiresAtEpoch, secret)}
 * </pre>
 *
 * <p>The secret comes from {@code APP_QR_SIGNING_SECRET} / {@code app.qr-signing-secret}.
 * If unset in dev/test, we fall back to an ephemeral per-JVM secret — useful for tests
 * but issued tokens won't survive a restart. Prod deploys MUST set the env var.
 *
 * <p>This service has no IO beyond the config property — verification is a pure
 * MAC comparison + expiry check, so callers can unit-test it without a DB.
 */
@Service
@Slf4j
public class QrTokenService {

    private static final String MAC_ALGO = "HmacSHA256";
    private static final String SEPARATOR = ".";

    private final String secret;

    public QrTokenService(@Value("${app.qr-signing-secret:}") String secret) {
        this.secret = secret;
    }

    @PostConstruct
    void validate() {
        if (secret == null || secret.isBlank()) {
            log.warn("app.qr-signing-secret is not set; using an ephemeral random "
                    + "secret. QR tokens will not survive restarts until "
                    + "APP_QR_SIGNING_SECRET is configured.");
        }
    }

    /** Encode a token for the given qr row id + absolute expiry (epoch seconds). */
    public String sign(long qrId, long expiresAtEpochSeconds) {
        String payload = qrId + SEPARATOR + expiresAtEpochSeconds;
        byte[] sig = hmac(payload);
        return payload + SEPARATOR + base64UrlEncode(sig);
    }

    /**
     * Verify a token. Returns the decoded claims, or throws
     * {@link InvalidTokenException} if the signature is bad, the format is
     * malformed, or the token is expired.
     */
    public TokenClaims verify(String token, long nowEpochSeconds) {
        if (token == null || token.isBlank()) {
            throw new InvalidTokenException("token is blank");
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            throw new InvalidTokenException("token must have 3 segments");
        }
        long qrId;
        long exp;
        try {
            qrId = Long.parseLong(parts[0]);
            exp = Long.parseLong(parts[1]);
        } catch (NumberFormatException e) {
            throw new InvalidTokenException("token id/exp not numeric");
        }

        byte[] expected = hmac(parts[0] + SEPARATOR + parts[1]);
        byte[] provided;
        try {
            provided = Base64.getUrlDecoder().decode(parts[2]);
        } catch (IllegalArgumentException e) {
            throw new InvalidTokenException("signature not valid base64url");
        }
        if (!MessageDigest.isEqual(expected, provided)) {
            throw new InvalidTokenException("signature mismatch");
        }
        if (exp < nowEpochSeconds) {
            throw new InvalidTokenException("token expired");
        }
        return new TokenClaims(qrId, exp);
    }

    private byte[] hmac(String payload) {
        try {
            Mac mac = Mac.getInstance(MAC_ALGO);
            mac.init(new SecretKeySpec(effectiveSecret().getBytes(StandardCharsets.UTF_8), MAC_ALGO));
            return mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private String effectiveSecret() {
        return (secret == null || secret.isBlank()) ? DEV_SECRET : secret;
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

    public static class InvalidTokenException extends RuntimeException {
        public InvalidTokenException(String message) {
            super(message);
        }
    }
}
