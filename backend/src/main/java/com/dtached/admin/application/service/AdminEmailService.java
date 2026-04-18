package com.dtached.admin.application.service;


import com.dtached.notification.domain.entity.EmailLog;
import com.dtached.notification.domain.entity.Notification;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.audit.application.service.AuditService;
import com.dtached.notification.application.service.EmailService;
import com.dtached.notification.application.service.RecipientResolverService;
import com.dtached.notification.domain.entity.EmailLog;
import com.dtached.notification.infrastructure.repository.EmailLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminEmailService {

    private final EmailService emailService;
    private final EmailLogRepository emailLogRepository;
    private final AuditService auditService;
    private final RecipientResolverService recipientResolverService;

    // ─── Preview ───

    public Map<String, Object> previewBulkEmail(String type) {
        List<Map<String, Object>> recipients = resolveRecipients(type);

        List<Map<String, Object>> preview = recipients.stream()
                .limit(20)
                .collect(Collectors.toList());

        return Map.of(
                "recipientCount", recipients.size(),
                "recipients", preview
        );
    }

    // ─── Bulk send ───

    public Map<String, Object> sendBulkEmail(String type, Long adminUserId) {
        String batchId = UUID.randomUUID().toString();
        List<Map<String, Object>> recipients = resolveRecipients(type);

        int successCount = 0;
        int failureCount = 0;
        List<String> failedEmails = new ArrayList<>();

        for (Map<String, Object> recipient : recipients) {
            String email = (String) recipient.get("email");
            String name = (String) recipient.get("name");
            Long userId = (Long) recipient.get("userId");

            boolean success = sendByType(type, email, name, recipient);

            emailLogRepository.save(EmailLog.builder()
                    .batchId(batchId)
                    .emailType(type)
                    .recipientEmail(email)
                    .recipientName(name)
                    .recipientUserId(userId)
                    .subject(subjectForType(type))
                    .status(success ? "SENT" : "FAILED")
                    .errorMessage(success ? null : "Send failed")
                    .sentBy(adminUserId)
                    .createdAt(LocalDateTime.now())
                    .build());

            if (success) {
                successCount++;
            } else {
                failureCount++;
                failedEmails.add(email);
            }
        }

        auditService.logAction("EMAIL", null, "BULK_SEND", adminUserId, null,
                "Bulk email [" + type + "] sent to " + recipients.size() + " recipients (batch " + batchId + ")");

        return Map.of(
                "batchId", batchId,
                "totalRecipients", recipients.size(),
                "successCount", successCount,
                "failureCount", failureCount,
                "failedEmails", failedEmails
        );
    }

    // ─── Custom email ───

    public Map<String, Object> sendCustomEmail(String subject, String body, String recipientGroup,
                                                List<Long> specificUserIds, Long adminUserId) {
        String batchId = UUID.randomUUID().toString();

        List<User> users = recipientResolverService.resolveCustomRecipientUsers(recipientGroup, specificUserIds);

        int successCount = 0;
        int failureCount = 0;
        List<String> failedEmails = new ArrayList<>();

        for (User user : users) {
            String recipientName = buildUserName(user);
            boolean success = trySendCustomAdminEmail(user.getEmail(), recipientName, subject, body);

            emailLogRepository.save(EmailLog.builder()
                    .batchId(batchId)
                    .emailType("custom-" + recipientGroup)
                    .recipientEmail(user.getEmail())
                    .recipientName(recipientName)
                    .recipientUserId(user.getId())
                    .subject(subject)
                    .status(success ? "SENT" : "FAILED")
                    .errorMessage(success ? null : "Send failed")
                    .sentBy(adminUserId)
                    .createdAt(LocalDateTime.now())
                    .build());

            if (success) {
                successCount++;
            } else {
                failureCount++;
                failedEmails.add(user.getEmail());
            }
        }

        auditService.logAction("EMAIL", null, "CUSTOM_SEND", adminUserId, null,
                "Custom email [" + subject + "] sent to " + users.size() + " recipients (" + recipientGroup + ", batch " + batchId + ")");

        return Map.of(
                "batchId", batchId,
                "totalRecipients", users.size(),
                "successCount", successCount,
                "failureCount", failureCount,
                "failedEmails", failedEmails
        );
    }

    // ─── Individual email ───

    public Map<String, Object> sendIndividualEmail(Long userId, String subject, String body, Long adminUserId) {
        User user = recipientResolverService.resolveUserById(userId);

        String batchId = UUID.randomUUID().toString();
        String recipientName = buildUserName(user);

        boolean success = trySendCustomAdminEmail(user.getEmail(), recipientName, subject, body);

        emailLogRepository.save(EmailLog.builder()
                .batchId(batchId)
                .emailType("individual")
                .recipientEmail(user.getEmail())
                .recipientName(recipientName)
                .recipientUserId(user.getId())
                .subject(subject)
                .status(success ? "SENT" : "FAILED")
                .errorMessage(success ? null : "Send failed")
                .sentBy(adminUserId)
                .createdAt(LocalDateTime.now())
                .build());

        auditService.logAction("EMAIL", userId, "INDIVIDUAL_SEND", adminUserId, null,
                "Individual email [" + subject + "] sent to " + user.getEmail());

        return Map.of(
                "batchId", batchId,
                "recipientEmail", user.getEmail(),
                "recipientName", recipientName,
                "status", success ? "SENT" : "FAILED"
        );
    }

    // ─── History ───

    public Page<EmailLog> getEmailHistory(int page, int size) {
        return emailLogRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(page, size));
    }

    // ─── Admin identity resolution ───

    /**
     * Resolves the authenticated admin's user ID from their email address.
     * Used by the controller to pass the admin ID into bulk/custom/individual email operations.
     */
    public Long resolveAdminId(String email) {
        return recipientResolverService.resolveUserByEmail(email).getId();
    }

    // ─── Private: resolve recipients by type ───

    private List<Map<String, Object>> resolveRecipients(String type) {
        return recipientResolverService.resolve(type);
    }

    // ─── Private: send helpers ───

    private boolean sendByType(String type, String email, String name, Map<String, Object> recipient) {
        try {
            switch (type) {
                case "incomplete-profiles" -> emailService.sendIncompleteProfileReminder(email, name);
                case "coaches-no-players" -> {
                    String teamName = (String) recipient.getOrDefault("teamName", "your team");
                    emailService.sendCoachesNoPlayersReminder(email, name, teamName);
                }
                case "free-agents" -> emailService.sendFreeAgentReminder(email, name);
                case "event-deadline" -> {
                    String eventName = (String) recipient.getOrDefault("eventName", "the event");
                    String deadlineStr = (String) recipient.getOrDefault("deadline", "soon");
                    emailService.sendEventDeadlineReminder(email, name, eventName, deadlineStr);
                }
                case "payment-reminder" -> emailService.sendPaymentReminder(email, name);
                default -> { return false; }
            }
            return true;
        } catch (Exception e) {
            log.error("Failed to send {} email to {}: {}", type, email, e.getMessage());
            return false;
        }
    }

    private boolean trySendCustomAdminEmail(String to, String recipientName, String subject, String body) {
        try {
            emailService.sendCustomAdminEmail(to, recipientName, subject, body);
            return true;
        } catch (Exception e) {
            log.error("Failed to send custom email to {}: {}", to, e.getMessage());
            return false;
        }
    }

    private String subjectForType(String type) {
        return switch (type) {
            case "incomplete-profiles" -> "Complete Your Player Profile";
            case "coaches-no-players" -> "Your Team Needs Players";
            case "free-agents" -> "Join a Team on Dtached";
            case "event-deadline" -> "Event Registration Deadline Approaching";
            case "payment-reminder" -> "Player Card Payment Pending";
            default -> "Dtached Notification";
        };
    }

    private String buildUserName(User user) {
        return RecipientResolverService.buildUserName(user);
    }
}
