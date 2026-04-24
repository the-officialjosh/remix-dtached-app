package com.dtached.checkin.application.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Emits a WARN log whenever a QR token fails signature verification (issue
 * #795 H.2). Keeping it a dedicated component means we can swap the sink
 * later (audit table, metrics counter, alerting pipeline) without touching
 * {@link QrTokenService}.
 */
@Component
@Slf4j
public class TamperDetectionLogger {

    /** Record a signature mismatch. {@code label} may be {@code null} for legacy 3-segment tokens. */
    public void logFailure(String label, Long qrId) {
        log.warn("QR token signature mismatch label={} qrId={}", label, qrId);
    }
}
