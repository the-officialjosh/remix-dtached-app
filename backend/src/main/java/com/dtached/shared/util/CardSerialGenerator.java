package com.dtached.shared.util;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.InvalidKeyException;
import java.util.Base64;

/**
 * Produces a display-only serial for the digital player card ({@code XXXX-XXXX}
 * Crockford-base32 of HMAC-SHA256(playerId, secret)).
 *
 * <p>The card's visible serial must not equal {@code playerTag} — the tag is
 * the key for {@code POST /api/teams/join-by-tag}, and the card is shareable
 * (screenshots, export video), so a coach viewing the card could otherwise
 * invite the player onto their own team without consent.
 *
 * <p>Deterministic per player. Irreversible without the secret. Rotating
 * {@code app.card-serial-secret} rotates every serial with no data migration.
 */
@Component
@Slf4j
public class CardSerialGenerator {

    // Crockford's base32: no I, L, O, U — unambiguous for on-card display.
    private static final char[] ALPHABET =
            "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();

    private final String secret;

    public CardSerialGenerator(@Value("${app.card-serial-secret:}") String secret) {
        this.secret = secret;
    }

    @PostConstruct
    void validate() {
        if (secret == null || secret.isBlank()) {
            // Dev/test fallback — regenerated every boot, so serials won't be
            // stable across restarts but the app still runs. Prod deploys must
            // set CARD_SERIAL_SECRET.
            log.warn("app.card-serial-secret is not set; using an ephemeral random secret. "
                    + "Card serials will change across restarts until the env var is configured.");
        }
    }

    public String serialFor(Long playerId) {
        if (playerId == null) return null;
        String key = (secret == null || secret.isBlank()) ? devSecret() : secret;
        byte[] digest = hmac(key, String.valueOf(playerId));
        String encoded = encodeBase32(digest, 8); // 8 characters total
        return encoded.substring(0, 4) + "-" + encoded.substring(4);
    }

    private static byte[] hmac(String key, String message) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }

    private static String encodeBase32(byte[] bytes, int chars) {
        // 5 bits per char — take top-most chars*5 bits from the digest.
        long bits = 0;
        int bitCount = 0;
        StringBuilder sb = new StringBuilder(chars);
        int i = 0;
        while (sb.length() < chars && i < bytes.length) {
            bits = (bits << 8) | (bytes[i] & 0xFFL);
            bitCount += 8;
            i++;
            while (bitCount >= 5 && sb.length() < chars) {
                int idx = (int) ((bits >> (bitCount - 5)) & 0x1F);
                sb.append(ALPHABET[idx]);
                bitCount -= 5;
            }
        }
        return sb.toString();
    }

    // Ephemeral dev secret — a single random value per JVM boot so different
    // player IDs still produce different serials during local testing.
    private static final String DEV_SECRET;
    static {
        byte[] buf = new byte[32];
        new SecureRandom().nextBytes(buf);
        DEV_SECRET = Base64.getEncoder().encodeToString(buf);
    }
    private String devSecret() { return DEV_SECRET; }
}
