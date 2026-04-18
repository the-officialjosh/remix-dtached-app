package com.dtached.auth.infrastructure.jwt;

import com.dtached.auth.domain.entity.User;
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
import com.dtached.auth.domain.entity.RefreshToken;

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
    /** Claim value for admin impersonation tokens. */
    public static final String PURPOSE_IMPERSONATION = "impersonation";

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_TOKEN_VERSION = "tv";
    private static final String CLAIM_PURPOSE = "purpose";
    private static final String CLAIM_ADMIN = "admin";

    private final JwtEncoder encoder;
    private final MacAlgorithm macAlgorithm;
    private final long accessExpirationMs;
    private final long pendingAuthExpirationMs;
    private final long refreshExpirationMs;
    private final long impersonationExpirationMs;

    public DtachedJwtEncoder(
            JwtEncoder encoder,
            MacAlgorithm macAlgorithm,
            @Value("${app.jwt.expiration-ms}") long accessExpirationMs,
            @Value("${app.jwt.pending-auth-expiration-ms:300000}") long pendingAuthExpirationMs,
            @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs,
            @Value("${app.jwt.impersonation-expiration-ms:1800000}") long impersonationExpirationMs
    ) {
        this.encoder = encoder;
        this.macAlgorithm = macAlgorithm;
        this.accessExpirationMs = accessExpirationMs;
        this.pendingAuthExpirationMs = pendingAuthExpirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
        this.impersonationExpirationMs = impersonationExpirationMs;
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
     * Issue a scoped impersonation token for the admin-acting-as-user flow.
     * Claim shape mirrors {@link #issueAccessToken(User)} (sub/role/tv track
     * the target user so downstream authorization behaves as if the admin
     * IS the target), with two differences:
     * <ul>
     *   <li>{@code purpose=impersonation} — lets audit logging and future
     *       validators distinguish impersonation sessions from real logins.</li>
     *   <li>{@code admin=<adminEmail>} — attributes the acting administrator
     *       so a leaked token traces back to the originator.</li>
     * </ul>
     * TTL is shorter than a regular access token (30 min default) to cap the
     * blast radius of a leaked or forgotten impersonation bearer.
     */
    public String issueImpersonationToken(User target, String adminEmail) {
        String role = target.getRole() != null ? target.getRole().name() : "UNCONFIRMED";
        int tokenVersion = target.getTokenVersion() != null ? target.getTokenVersion() : 0;

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(target.getEmail())
                .claim(CLAIM_ROLE, role)
                .claim(CLAIM_TOKEN_VERSION, tokenVersion)
                .claim(CLAIM_PURPOSE, PURPOSE_IMPERSONATION)
                .claim(CLAIM_ADMIN, adminEmail)
                .issuedAt(now)
                .expiresAt(now.plusMillis(impersonationExpirationMs))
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
