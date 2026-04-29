package com.dtached.payment.application.service;

import com.dtached.payment.domain.entity.StripeWebhookEvent;
import com.dtached.payment.infrastructure.repository.StripeWebhookEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Writes a single audit row per Stripe webhook delivery (#943) in its own
 * transaction so the row persists even when the surrounding webhook handler
 * transaction rolls back (which is exactly when we most need the trail).
 *
 * <p>Lives as a separate bean so Spring's transactional proxy can apply
 * {@code Propagation.REQUIRES_NEW} — calling a {@code @Transactional}
 * method via {@code this.foo()} on the same bean would bypass the proxy.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StripeWebhookEventAuditWriter {

    /** Excerpt cap so a 1MB payload doesn't blow up the audit row. */
    private static final int MAX_EXCERPT = 1024;

    private final StripeWebhookEventRepository repository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(
            String stripeEventId,
            String eventType,
            boolean signaturePresent,
            String payload,
            boolean success,
            String errorMessage,
            Integer responseStatus
    ) {
        try {
            StripeWebhookEvent row = StripeWebhookEvent.builder()
                    .receivedAt(LocalDateTime.now())
                    .stripeEventId(stripeEventId)
                    .eventType(eventType)
                    .signaturePresent(signaturePresent)
                    .payloadExcerpt(truncate(payload))
                    .success(success)
                    .errorMessage(truncate(errorMessage, 4_000))
                    .responseStatus(responseStatus)
                    .build();
            repository.save(row);
        } catch (Exception e) {
            // Audit-log inserts are best-effort observability. Per CLAUDE.md,
            // never let an audit failure roll back the caller's transaction.
            log.error("[STRIPE-WEBHOOK-AUDIT] failed to persist audit row (eventId={}, type={}): {}",
                    stripeEventId, eventType, e.getMessage(), e);
        }
    }

    private static String truncate(String s) {
        return truncate(s, MAX_EXCERPT);
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
