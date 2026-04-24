package com.dtached.checkin.application.service;

import com.dtached.checkin.api.response.CheckinVerifyResponse;
import com.dtached.checkin.api.response.QrIssueResponse;
import com.dtached.checkin.domain.entity.PlayerEventQr;
import com.dtached.checkin.infrastructure.repository.PlayerEventQrRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * Issues and redeems player-event check-in QR tokens (issue #779 H.1).
 *
 * <p>One QR row per {@code PlayerEventRegistration} — re-issuing rotates the
 * expiry on the existing row instead of creating a second. Redemption is a
 * state transition on {@code redeemed_at}: a token that verifies cleanly but
 * points at an already-redeemed QR surfaces {@code alreadyRedeemed=true} so
 * operators on the gate can see it without 500-ing.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CheckinService {

    private static final Duration DEFAULT_TTL = Duration.ofHours(24);

    private final PlayerEventQrRepository qrRepository;
    private final QrTokenService qrTokenService;

    /**
     * Issue (or rotate) a QR token for the given player-event registration.
     */
    @Transactional
    public QrIssueResponse issue(Long registrationId) {
        if (registrationId == null) {
            throw new IllegalArgumentException("registrationId is required");
        }
        Instant nowInstant = Instant.now();
        Instant expiresInstant = nowInstant.plus(DEFAULT_TTL);
        LocalDateTime now = LocalDateTime.ofInstant(nowInstant, ZoneOffset.UTC);
        LocalDateTime expires = LocalDateTime.ofInstant(expiresInstant, ZoneOffset.UTC);

        PlayerEventQr qr = qrRepository.findByPlayerEventRegistrationId(registrationId)
                .orElseGet(() -> PlayerEventQr.builder()
                        .playerEventRegistrationId(registrationId)
                        .issuedAt(now)
                        .expiresAt(expires)
                        .build());
        qr.setIssuedAt(now);
        qr.setExpiresAt(expires);
        qr.setRedeemedAt(null);
        qr = qrRepository.save(qr);

        String token = qrTokenService.sign(qr.getId(), expiresInstant.getEpochSecond());
        return QrIssueResponse.builder()
                .qrId(qr.getId())
                .token(token)
                .issuedAt(now)
                .expiresAt(expires)
                .build();
    }

    /**
     * Verify a token without mutating state (gate-side pre-flight).
     */
    @Transactional(readOnly = true)
    public CheckinVerifyResponse verify(String token) {
        QrTokenService.TokenClaims claims = qrTokenService.verify(token, Instant.now().getEpochSecond());
        PlayerEventQr qr = qrRepository.findById(claims.qrId())
                .orElseThrow(() -> new QrTokenService.InvalidTokenException(
                        "qr not found: " + claims.qrId()));
        return CheckinVerifyResponse.builder()
                .qrId(qr.getId())
                .registrationId(qr.getPlayerEventRegistrationId())
                .issuedAt(qr.getIssuedAt())
                .expiresAt(qr.getExpiresAt())
                .alreadyRedeemed(qr.getRedeemedAt() != null)
                .redeemedAt(qr.getRedeemedAt())
                .build();
    }

    /**
     * Redeem a token, marking the QR as used. Idempotent: redeeming an already
     * redeemed token returns {@code alreadyRedeemed=true} without mutating.
     */
    @Transactional
    public CheckinVerifyResponse redeem(String token) {
        QrTokenService.TokenClaims claims = qrTokenService.verify(token, Instant.now().getEpochSecond());
        PlayerEventQr qr = qrRepository.findById(claims.qrId())
                .orElseThrow(() -> new EntityNotFoundException(
                        "qr not found: " + claims.qrId()));
        boolean already = qr.getRedeemedAt() != null;
        if (!already) {
            qr.setRedeemedAt(LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC));
            qr = qrRepository.save(qr);
        }
        return CheckinVerifyResponse.builder()
                .qrId(qr.getId())
                .registrationId(qr.getPlayerEventRegistrationId())
                .issuedAt(qr.getIssuedAt())
                .expiresAt(qr.getExpiresAt())
                .alreadyRedeemed(already)
                .redeemedAt(qr.getRedeemedAt())
                .build();
    }
}
