package com.dtached.notification.port;

import java.time.LocalDateTime;

/**
 * Read-model projection of the {@code email_log} table for cross-domain
 * callers (notably the admin email-history view).
 *
 * <p>Flat record, no JPA metadata — keeps the
 * {@code notification.domain.entity.EmailLog} entity an implementation
 * detail of the notification module.</p>
 */
public record EmailLogEntry(
        Long id,
        String batchId,
        String emailType,
        String recipientEmail,
        String recipientName,
        Long recipientUserId,
        String subject,
        String status,
        String errorMessage,
        Long sentBy,
        LocalDateTime createdAt) {
}
