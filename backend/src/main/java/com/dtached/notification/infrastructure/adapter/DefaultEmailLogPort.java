package com.dtached.notification.infrastructure.adapter;

import com.dtached.notification.domain.entity.EmailLog;
import com.dtached.notification.infrastructure.repository.EmailLogRepository;
import com.dtached.notification.port.EmailLogEntry;
import com.dtached.notification.port.EmailLogPort;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Default {@link EmailLogPort} adapter, backed by the existing
 * {@link EmailLogRepository}.
 *
 * <p>Persists rows using the JPA {@link EmailLog} entity internally but
 * exposes only flat {@link EmailLogEntry} records on the port surface so
 * the entity stays a notification-module implementation detail.</p>
 */
@Component
@RequiredArgsConstructor
class DefaultEmailLogPort implements EmailLogPort {

    private final EmailLogRepository emailLogRepository;

    @Override
    public void logEmail(String batchId, String emailType, String recipientEmail,
                         String recipientName, Long recipientUserId, String subject,
                         String status, String errorMessage, Long sentBy) {
        emailLogRepository.save(EmailLog.builder()
                .batchId(batchId)
                .emailType(emailType)
                .recipientEmail(recipientEmail)
                .recipientName(recipientName)
                .recipientUserId(recipientUserId)
                .subject(subject)
                .status(status)
                .errorMessage(errorMessage)
                .sentBy(sentBy)
                .createdAt(LocalDateTime.now())
                .build());
    }

    @Override
    public Page<EmailLogEntry> findAllOrderByCreatedAtDesc(int page, int size) {
        return emailLogRepository
                .findAllByOrderByCreatedAtDesc(PageRequest.of(page, size))
                .map(DefaultEmailLogPort::toEntry);
    }

    private static EmailLogEntry toEntry(EmailLog log) {
        return new EmailLogEntry(
                log.getId(),
                log.getBatchId(),
                log.getEmailType(),
                log.getRecipientEmail(),
                log.getRecipientName(),
                log.getRecipientUserId(),
                log.getSubject(),
                log.getStatus(),
                log.getErrorMessage(),
                log.getSentBy(),
                log.getCreatedAt());
    }
}
