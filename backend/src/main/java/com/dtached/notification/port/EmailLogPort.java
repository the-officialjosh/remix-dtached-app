package com.dtached.notification.port;

import org.springframework.data.domain.Page;

/**
 * Notification-owned port exposing persistence and paginated reads over
 * the {@code email_log} table without leaking
 * {@code notification.domain.entity.EmailLog} or
 * {@code notification.infrastructure.repository.EmailLogRepository} to
 * cross-domain callers.
 *
 * <p>Consumed by {@code AdminEmailService} to batch-persist per-
 * recipient send outcomes and expose a history page to the admin
 * dashboard.</p>
 */
public interface EmailLogPort {

    /**
     * Persist a single email-log row.
     *
     * @param batchId       correlates multiple recipients of one send
     * @param emailType     type tag (e.g. {@code "free-agents"},
     *                      {@code "custom-all-players"},
     *                      {@code "individual"})
     * @param recipientEmail destination address
     * @param recipientName display name at the time of send
     * @param recipientUserId user id at the time of send; nullable
     * @param subject       subject line as sent
     * @param status        {@code "SENT"} or {@code "FAILED"}
     * @param errorMessage  nullable; populated on failures
     * @param sentBy        id of the admin who triggered the send
     */
    void logEmail(String batchId, String emailType, String recipientEmail,
                  String recipientName, Long recipientUserId, String subject,
                  String status, String errorMessage, Long sentBy);

    /**
     * Paginated email history ordered by creation time desc.
     * Returns a page of {@link EmailLogEntry} records so the caller
     * never sees the {@code EmailLog} entity.
     */
    Page<EmailLogEntry> findAllOrderByCreatedAtDesc(int page, int size);
}
