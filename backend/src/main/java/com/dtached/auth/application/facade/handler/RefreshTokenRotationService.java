package com.dtached.auth.application.facade.handler;

import com.dtached.audit.application.service.AuditService;
import com.dtached.auth.application.facade.AuthContext;
import com.dtached.auth.application.facade.AuthFailureReason;
import com.dtached.auth.application.facade.AuthMethod;
import com.dtached.auth.application.facade.AuthResult;
import com.dtached.auth.domain.entity.RefreshToken;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.RefreshTokenRepository;
import com.dtached.notification.port.NotificationPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

/**
 * Extracted from {@code DefaultAuthenticationFacade} (W5, #680).
 *
 * <p>Owns refresh-token family rotation plus the #357 replay-detection
 * pipeline. Worthy of its own module because its correctness is
 * security-critical:
 *
 * <ul>
 *   <li>Any non-null, non-blank refresh token string → either produces a
 *       fresh {@link AuthResult.Authenticated} with a rotated token
 *       sharing the parent's {@code familyId}, or a {@link AuthResult.Failed}
 *       with the specific message key that distinguishes missing /
 *       invalid / replay-detected rejections.</li>
 *   <li>A presented-but-already-revoked token (replay) revokes every
 *       sibling in the family, audits, and notifies the user — all
 *       best-effort so an audit or notification outage cannot turn a
 *       replay into an apparent success.</li>
 *   <li>{@link #logout(String, AuthContext)} is an idempotent no-op for
 *       blank / null tokens so clients can call it freely.</li>
 * </ul>
 *
 * <p>The refresh flow is stamped as {@link AuthMethod#PASSWORD} for
 * the audit row to match historical behaviour — the original credential
 * type is not tracked on the refresh token itself.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenRotationService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditService auditService;
    private final NotificationPort notificationPort;
    private final JwtMintingService jwtMintingService;

    /**
     * Exchange a refresh token for a new access + refresh pair, rotating
     * the refresh token on the parent's family chain.
     *
     * <p>Guarded against null/blank, unknown, expired, and replayed
     * tokens — each maps to a distinct {@link AuthResult.Failed} message
     * key so the HTTP layer can surface the right client message without
     * introducing an enumeration oracle.
     */
    @Transactional
    public AuthResult refresh(String refreshTokenStr, AuthContext context) {
        if (refreshTokenStr == null || refreshTokenStr.isBlank()) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    "auth.refresh.missing");
        }

        Optional<RefreshToken> found = refreshTokenRepository.findByToken(refreshTokenStr);
        if (found.isEmpty()) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    "auth.refresh.invalid");
        }

        RefreshToken rt = found.get();

        // #357 — replay detection. A token found but already revoked means the
        // chain has rotated past it; the presenter either is (a) a legitimate
        // client that raced its own rotation (rare — both tokens reach the
        // server within a few ms) or (b) an attacker replaying a stolen,
        // previously-rotated refresh token.
        //
        // We cannot distinguish (a) from (b) from this side of the wire, so
        // per RFC 6749 §10.4 we always treat a revoked-token replay as a
        // compromise signal: revoke every still-live sibling in the family,
        // audit, and notify the user. The legitimate client retry cost is a
        // forced re-login — a tolerable price for defense against an actual
        // token-theft chain.
        if (Boolean.TRUE.equals(rt.getRevoked())) {
            handleRefreshTokenReplay(rt);
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    "auth.refresh.replay-detected");
        }

        if (rt.isExpired()) {
            return new AuthResult.Failed(
                    AuthFailureReason.INVALID_CREDENTIALS,
                    "auth.refresh.invalid");
        }

        rt.revoke();
        refreshTokenRepository.save(rt);

        User user = rt.getUser();
        log.info("TOKEN REFRESHED for {} (userId={})", user.getEmail(), user.getId());
        // Rotated token inherits the family id — every descendant of the
        // original login shares it so a later replay detection can revoke
        // the whole chain.
        return jwtMintingService.authenticatedResultForRotation(
                user, AuthMethod.PASSWORD, rt.getFamilyId());
    }

    /**
     * Revoke the supplied refresh token. Silent no-op if the token is
     * blank so clients can call this idempotently.
     */
    @Transactional
    public void logout(String refreshToken, AuthContext context) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenRepository.revokeByToken(refreshToken);
            log.info("Refresh token revoked on logout");
        }
    }

    /**
     * Handle a presented-but-already-revoked refresh token (#357) — revoke
     * the entire rotation family, emit an audit event, and push a notification
     * to the user about the suspicious activity. Best-effort: any step that
     * throws is logged but does not short-circuit the caller's rejection
     * response.
     */
    private void handleRefreshTokenReplay(RefreshToken rt) {
        UUID familyId = rt.getFamilyId();
        User user = rt.getUser();
        Long userId = user != null ? user.getId() : null;

        int revokedCount = 0;
        try {
            revokedCount = refreshTokenRepository.revokeFamily(familyId);
        } catch (Exception e) {
            log.error("Failed to revoke refresh-token family {} on replay", familyId, e);
        }

        log.warn("REFRESH_TOKEN_REPLAY_DETECTED userId={} familyId={} revokedSiblings={}",
                userId, familyId, revokedCount);

        try {
            auditService.logAction(
                    "USER",
                    userId,
                    "REFRESH_TOKEN_REPLAY_DETECTED",
                    userId,
                    auditService.buildSnapshot(
                            "familyId", familyId.toString(),
                            "revokedSiblings", revokedCount),
                    "Replay of a previously-rotated refresh token detected; "
                            + "family revoked (" + revokedCount + " sibling tokens).");
        } catch (Exception e) {
            log.error("Failed to audit REFRESH_TOKEN_REPLAY_DETECTED for user #{}", userId, e);
        }

        if (userId != null) {
            try {
                notificationPort.send(
                        userId,
                        "SECURITY_ALERT",
                        "Suspicious activity detected",
                        "We detected a replay of a previously-used refresh token. "
                                + "All active sessions for your account have been revoked. "
                                + "Please log in again.",
                        null);
            } catch (Exception e) {
                log.error("Failed to notify user #{} about refresh-token replay", userId, e);
            }
        }
    }
}
