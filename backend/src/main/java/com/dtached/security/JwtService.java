package com.dtached.security;

import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    /** Purpose claim value for regular access tokens. */
    public static final String PURPOSE_ACCESS = "access";

    /**
     * Purpose claim value for pending-auth (2FA step-up) tokens.
     *
     * <p>CRITICAL: tokens stamped with this purpose MUST NOT be accepted as
     * access tokens by {@link #isTokenValid(String)} or {@link JwtAuthFilter}.
     * Mixing the two would let a 1st-factor bearer bypass 2FA entirely.
     */
    public static final String PURPOSE_PENDING_AUTH = "pending_auth";

    private static final String CLAIM_PURPOSE = "purpose";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_TOKEN_VERSION = "tv";

    private final SecretKey signingKey;
    private final long expirationMs;
    private final long refreshExpirationMs;
    private final long pendingAuthExpirationMs;

    @Autowired
    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration-ms}") long expirationMs,
            @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshExpirationMs
    ) {
        // @Autowired is REQUIRED here: this class has two public constructors,
        // and Spring 6+ refuses to auto-select one when multiple are ambiguous.
        // Without the annotation, Spring falls back to looking for a no-arg
        // constructor and throws BeanInstantiationException: "No default
        // constructor found" at context refresh. The 4-arg constructor below
        // is test-only and must NEVER be chosen by the container.
        this(secret, expirationMs, refreshExpirationMs, 300_000L); // 5 minutes default for pending-auth
    }

    /** Test/advanced constructor that exposes pending-auth TTL. */
    public JwtService(String secret, long expirationMs, long refreshExpirationMs, long pendingAuthExpirationMs) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
        this.refreshExpirationMs = refreshExpirationMs;
        this.pendingAuthExpirationMs = pendingAuthExpirationMs;
    }

    public String generateToken(String email, String role) {
        return generateToken(email, role, 0);
    }

    public String generateToken(String email, String role, int tokenVersion) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        return Jwts.builder()
                .subject(email)
                .claim(CLAIM_ROLE, role)
                .claim(CLAIM_TOKEN_VERSION, tokenVersion)
                .claim(CLAIM_PURPOSE, PURPOSE_ACCESS)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    /**
     * Issue a short-lived pending-auth token for 2FA step-up.
     *
     * <p>Stamped with a distinct {@code purpose=pending_auth} claim —
     * {@link #isTokenValid(String)} rejects this, so it cannot establish a
     * Spring Security context. Use {@link #validatePendingAuthTokenAndExtractEmail(String)}
     * when consuming it from the 2FA endpoint.
     */
    public String generatePendingAuthToken(String email) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + pendingAuthExpirationMs);

        return Jwts.builder()
                .subject(email)
                .claim(CLAIM_PURPOSE, PURPOSE_PENDING_AUTH)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public String extractEmail(String token) {
        return extractClaims(token).getSubject();
    }

    public String extractRole(String token) {
        return extractClaims(token).get(CLAIM_ROLE, String.class);
    }

    public String extractPurpose(String token) {
        String purpose = extractClaims(token).get(CLAIM_PURPOSE, String.class);
        // Legacy tokens issued before the purpose claim was added default to access.
        return purpose != null ? purpose : PURPOSE_ACCESS;
    }

    public Integer extractTokenVersion(String token) {
        Integer tv = extractClaims(token).get(CLAIM_TOKEN_VERSION, Integer.class);
        return tv != null ? tv : 0;
    }

    /**
     * True only for access tokens with a valid signature and expiry.
     *
     * <p>Pending-auth tokens deliberately fail this check so they cannot
     * grant access via {@link JwtAuthFilter}. Malformed or expired tokens
     * also return false.
     */
    public boolean isTokenValid(String token) {
        try {
            Claims claims = extractClaims(token);
            String purpose = claims.get(CLAIM_PURPOSE, String.class);
            // Accept legacy tokens with no purpose claim AND explicit access tokens.
            // Reject anything else (notably PURPOSE_PENDING_AUTH).
            return purpose == null || PURPOSE_ACCESS.equals(purpose);
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * True only for access tokens. Stricter than {@link #isTokenValid(String)}
     * in that it does not consider the purpose claim being absent —
     * callers that specifically care about access-token classification
     * should use this helper.
     */
    public boolean isAccessToken(String token) {
        try {
            String purpose = extractPurpose(token);
            return PURPOSE_ACCESS.equals(purpose);
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Validate a pending-auth token (signature + expiry + purpose) and
     * return its subject (email). Throws {@link JwtException} on ANY
     * failure — including a token whose signature is valid but whose
     * purpose claim is not {@link #PURPOSE_PENDING_AUTH}. This guards
     * the 2FA endpoint against accepting regular access tokens.
     */
    public String validatePendingAuthTokenAndExtractEmail(String token) {
        Claims claims = extractClaims(token);
        String purpose = claims.get(CLAIM_PURPOSE, String.class);
        if (!PURPOSE_PENDING_AUTH.equals(purpose)) {
            throw new JwtException("Token is not a pending-auth token (purpose=" + purpose + ")");
        }
        return claims.getSubject();
    }

    private Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Generate a secure random refresh token string.
     */
    public String generateRefreshToken() {
        return UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * Get refresh token expiry duration in milliseconds.
     */
    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    /** Access token TTL in milliseconds (exposed for Authenticated results). */
    public long getAccessExpirationMs() {
        return expirationMs;
    }
}
