package com.dtached.auth.spring.jwt;

import com.dtached.model.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * JWT issuance for the authentication pipeline. Claim shape is identical
 * to the pre-RFC-E hand-rolled encoder so tokens issued either side of
 * the migration are interchangeable in the wild:
 *
 * <pre>
 *   sub     = user email
 *   role    = user's role (or "UNCONFIRMED" when null)
 *   tv      = token version (revocation counter)
 *   purpose = "access" | "pending_auth"
 *   iat, exp
 * </pre>
 *
 * <p>The {@code purpose} claim is load-bearing — see
 * {@link PurposeClaimValidator}. Refresh tokens stay opaque random strings
 * persisted to the {@code refresh_tokens} table; {@link #issueRefreshToken()}
 * just generates the token value, the caller persists it.
 */
@Component
public class DtachedJwtEncoder {

    /** Claim value for regular access tokens. */
    public static final String PURPOSE_ACCESS = "access";
    /** Claim value for 2FA step-up tokens. */
    public static final String PURPOSE_PENDING_AUTH = "pending_auth";

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_TOKEN_VERSION = "tv";
    private static final String CLAIM_PURPOSE = "purpose";

    private final JwtEncoder encoder;
    private final MacAlgorithm macAlgorithm;
    private final long accessExpirationMs;
    private final long pendingAuthExpirationMs;
    private final long refreshExpirationMs;

    public DtachedJwtEncoder(
            JwtEncoder encoder,
            MacAlgorithm macAlgorithm,
            @Value("${app.jwt.expiration-ms}") long accessExpirationMs,
            @Value("${app.jwt.pending-auth-expiration-ms:300000}") long pendingAuthExpirationMs,
            @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs
    ) {
        this.encoder = encoder;
        this.macAlgorithm = macAlgorithm;
        this.accessExpirationMs = accessExpirationMs;
        this.pendingAuthExpirationMs = pendingAuthExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
    }

    /**
     * Issue an access token with the full {@code sub/role/tv/purpose=access}
     * claim set. Null role is serialised as {@code "UNCONFIRMED"} — callers
     * in user-lifecycle flows (registration, email confirmation) can pass a
     * user whose role hasn't been selected yet and the claim stays non-null.
     */
    public String issueAccessToken(User user) {
        String role = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        int tokenVersion = user.getTokenVersion() != null ? user.getTokenVersion() : 0;

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getEmail())
                .claim(CLAIM_ROLE, role)
                .claim(CLAIM_TOKEN_VERSION, tokenVersion)
                .claim(CLAIM_PURPOSE, PURPOSE_ACCESS)
                .issuedAt(now)
                .expiresAt(now.plusMillis(accessExpirationMs))
                .build();

        return encode(claims);
    }

    /**
     * Issue a short-lived pending-auth token for 2FA step-up. Stamped with
     * {@code purpose=pending_auth} so the {@link PurposeClaimValidator}
     * rejects it on the access-token path.
     */
    public String issuePendingAuthToken(String email) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(email)
                .claim(CLAIM_PURPOSE, PURPOSE_PENDING_AUTH)
                .issuedAt(now)
                .expiresAt(now.plusMillis(pendingAuthExpirationMs))
                .build();

        return encode(claims);
    }

    /**
     * Generate an opaque refresh token value. Caller persists it to
     * {@code refresh_tokens}. Matches the legacy 2x-UUID-no-dashes shape
     * (64 lowercase-hex chars).
     */
    public String issueRefreshToken() {
        return UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
    }

    /** Access-token TTL (for populating {@code AuthResult.Authenticated.accessExpiresAt}). */
    public long getAccessExpirationMs() {
        return accessExpirationMs;
    }

    /** Refresh-token TTL (for building {@code RefreshToken.expiresAt}). */
    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    /** Pending-auth TTL (informational — set when issuing 2FA step-up). */
    public Duration getPendingAuthTtl() {
        return Duration.ofMillis(pendingAuthExpirationMs);
    }

    private String encode(JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(macAlgorithm).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
