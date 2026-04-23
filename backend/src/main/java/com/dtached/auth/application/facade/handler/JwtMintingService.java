package com.dtached.auth.application.facade.handler;

import com.dtached.auth.api.response.AuthResponse;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.domain.entity.RefreshToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.enums.AuthProvider;
import com.dtached.auth.infrastructure.jwt.DtachedJwtEncoder;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Extracted from {@code DefaultAuthenticationFacade} (W5, #680).
 *
 * <p>Owns the "I authenticated a user — now mint the JWTs and response"
 * concern that every credential path shared at the tail of its flow:
 *
 * <ul>
 *   <li>Initial refresh-token issuance (fresh {@code familyId}).</li>
 *   <li>Rotation refresh-token issuance (inherit parent {@code familyId} — see
 *       {@link RefreshTokenRotationService} for the caller side).</li>
 *   <li>Access-token minting + expiry computation.</li>
 *   <li>Full {@link AuthResponse} assembly with every user-profile field the
 *       frontend needs on login.</li>
 *   <li>The terminal {@link AuthResult.Authenticated} assembly — so handlers
 *       collapse the last five lines of each credential path into one call.</li>
 * </ul>
 *
 * <p>Stateless, Spring-managed; pure function of user + a key ({@code familyId}
 * or none) + an {@link AuthMethod}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JwtMintingService {

    private final DtachedJwtEncoder jwtEncoder;
    private final RefreshTokenRepository refreshTokenRepository;

    /**
     * Initial-login variant — a brand new rotation chain. A fresh {@code familyId}
     * is generated here so every descendant of this login shares it.
     */
    public String issueRefreshToken(User user) {
        return issueRefreshToken(user, UUID.randomUUID());
    }

    /**
     * Rotation variant — the new token is stamped with the parent token's
     * {@code familyId} so #357 replay detection can revoke the chain.
     */
    public String issueRefreshToken(User user, UUID familyId) {
        String tokenStr = jwtEncoder.issueRefreshToken();
        RefreshToken refreshToken = RefreshToken.builder()
                .token(tokenStr)
                .user(user)
                .familyId(familyId)
                .expiresAt(LocalDateTime.now().plusSeconds(jwtEncoder.getRefreshExpirationMs() / 1000))
                .build();
        refreshTokenRepository.save(refreshToken);
        return tokenStr;
    }

    /**
     * Mint a fresh access token + refresh token pair and wrap them in an
     * {@link AuthResult.Authenticated}. This is the terminal "happy path"
     * used by every credential handler (password, OAuth, TOTP, WebAuthn)
     * and by {@code linkOAuth}.
     */
    public AuthResult.Authenticated authenticatedResult(User user, AuthMethod method) {
        String accessToken = jwtEncoder.issueAccessToken(user);
        String refreshTokenStr = issueRefreshToken(user);
        Instant accessExpiry = Instant.now().plusMillis(jwtEncoder.getAccessExpirationMs());
        AuthResponse response = buildAuthResponse(user, accessToken, refreshTokenStr);
        return new AuthResult.Authenticated(
                user.getId(),
                accessToken,
                refreshTokenStr,
                accessExpiry,
                method,
                response);
    }

    /**
     * Rotation variant — used by the refresh flow where the new token must
     * carry the parent {@code familyId}.
     */
    public AuthResult.Authenticated authenticatedResultForRotation(User user, AuthMethod method, UUID familyId) {
        String accessToken = jwtEncoder.issueAccessToken(user);
        String refreshTokenStr = issueRefreshToken(user, familyId);
        Instant accessExpiry = Instant.now().plusMillis(jwtEncoder.getAccessExpirationMs());
        AuthResponse response = buildAuthResponse(user, accessToken, refreshTokenStr);
        return new AuthResult.Authenticated(
                user.getId(),
                accessToken,
                refreshTokenStr,
                accessExpiry,
                method,
                response);
    }

    /**
     * Builds the frontend-visible {@link AuthResponse}. Delegated here so the
     * per-handler paths don't each redundantly reach into every user-profile
     * field.
     */
    public AuthResponse buildAuthResponse(User user, String accessToken, String refreshToken) {
        return AuthResponse.builder()
                .token(accessToken)
                .refreshToken(refreshToken)
                .email(user.getEmail())
                .role(user.getRole() != null ? user.getRole().name() : null)
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .photoUrl(user.getPhotoUrl())
                .userId(user.getId())
                .userTag(user.getUserTag())
                .emailConfirmed(Boolean.TRUE.equals(user.getEmailConfirmed()))
                .needsRole(user.getRole() == null)
                .mustResetPassword(Boolean.TRUE.equals(user.getMustResetPassword()))
                .notifyTeamRequests(Boolean.TRUE.equals(user.getNotifyTeamRequests()))
                .notifyMatchUpdates(Boolean.TRUE.equals(user.getNotifyMatchUpdates()))
                .notifyEventEligibility(Boolean.TRUE.equals(user.getNotifyEventEligibility()))
                .notifyRosterLocks(Boolean.TRUE.equals(user.getNotifyRosterLocks()))
                .twoFactorEnabled(Boolean.TRUE.equals(user.getTwoFactorEnabled()))
                .accountType(user.getAccountType() != null ? user.getAccountType().name() : null)
                .createdAt(user.getCreatedAt() != null ? user.getCreatedAt().toString() : null)
                .oauthLinked(user.getAuthProvider() != null && user.getAuthProvider() != AuthProvider.LOCAL
                        && user.getProviderId() != null && !user.getProviderId().isBlank())
                .build();
    }
}
