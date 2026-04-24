package com.dtached.checkin.application.service;

import com.dtached.checkin.domain.entity.PlayerEventQr;
import com.dtached.checkin.infrastructure.repository.PlayerEventQrRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Soft-revokes individual QR tokens (issue #795 H.2).
 *
 * <p>Revocation is a row-level flag, not a delete — we keep the history so the
 * audit trail of "who scanned what" remains queryable. The verify path checks
 * {@link #isRevoked(Long)} after signature validation, which means a revoked
 * token returns HTTP 410 rather than a generic 401.
 */
@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class QrTokenRevocationService {

    private final PlayerEventQrRepository qrRepository;

    /**
     * Revoke a QR token. Idempotent — calling twice is a no-op after the first
     * call (the {@code revoked_at} timestamp is preserved).
     */
    public void revoke(Long qrId, Long byUserId, String reason) {
        PlayerEventQr qr = qrRepository.findById(qrId)
                .orElseThrow(() -> new EntityNotFoundException("qr not found: " + qrId));
        if (qr.getRevokedAt() != null) {
            log.debug("QR {} already revoked at {} — skipping", qrId, qr.getRevokedAt());
            return;
        }
        qr.setRevokedAt(LocalDateTime.now());
        qr.setRevokedByUserId(byUserId);
        qr.setRevokedReason(reason);
        qrRepository.save(qr);
        log.info("Revoked QR {} byUserId={} reason={}", qrId, byUserId, reason);
    }

    /**
     * Return true if the QR row is either missing ({@code EntityNotFoundException})
     * or has a non-null {@code revoked_at}. Throws when the id does not match any row.
     */
    @Transactional(readOnly = true)
    public boolean isRevoked(Long qrId) {
        // Existence check — throws if missing so caller sees a precise error.
        qrRepository.findById(qrId)
                .orElseThrow(() -> new EntityNotFoundException("qr not found: " + qrId));
        return qrRepository.findByIdAndRevokedAtIsNull(qrId).isEmpty();
    }

    /** Look up the revoked_at instant for a revoked qr. Used by the controller response. */
    @Transactional(readOnly = true)
    public LocalDateTime revokedAt(Long qrId) {
        return qrRepository.findById(qrId)
                .map(PlayerEventQr::getRevokedAt)
                .orElse(null);
    }
}
