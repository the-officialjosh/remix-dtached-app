package com.dtached.notification.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import com.dtached.notification.port.EmailAttachment;
import java.util.List;
import java.util.Map;

/**
 * Thin facade over the notification module's email collaborators.
 *
 * <p>Keeps the historical public API stable so listeners
 * ({@code TeamEmailListener}, {@code PaymentEmailListener}, …), the
 * {@link com.dtached.notification.infrastructure.adapter.DefaultEmailPort}
 * adapter, and other in-module callers do not change when the
 * implementation is reorganised. Each call delegates to whichever
 * collaborator owns the responsibility:
 *
 * <ul>
 *   <li>{@link EmailTemplateRenderer} — Handlebars-lite template loading,
 *       variable substitution, {@code {{#if}}/{{#unless}}} conditionals.</li>
 *   <li>{@link PostmarkClient} — raw Postmark SDK wrapper. Accepts an
 *       already-rendered subject + body and dispatches on the outbound or
 *       broadcast stream.</li>
 *   <li>{@link TransactionalEmailService} — single-recipient transactional
 *       flows (welcome, password, verification, team provisioning, …).</li>
 *   <li>{@link BroadcastEmailService} — bulk / broadcast-stream flows
 *       (reminders, deadline nudges, admin custom emails).</li>
 * </ul>
 *
 * <p>New emails should prefer calling the specific collaborator directly
 * rather than growing this facade further.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final PostmarkClient postmarkClient;
    private final TransactionalEmailService transactionalEmailService;
    private final BroadcastEmailService broadcastEmailService;

    // ─── Raw send passthroughs ───

    /**
     * Send a transactional email via Postmark (outbound stream).
     * For one-to-one emails with a pre-rendered body.
     */
    public boolean send(String to, String subject, String htmlBody) {
        return postmarkClient.send(to, subject, htmlBody);
    }

    /**
     * Send a broadcast/bulk email via Postmark (broadcast stream).
     * For one-to-many emails with a pre-rendered body.
     */
    public boolean sendBroadcast(String to, String subject, String htmlBody) {
        return postmarkClient.sendBroadcast(to, subject, htmlBody);
    }

    /** Whether outbound mail is actually enabled + configured (for honest admin feedback). */
    public boolean isMailEnabled() {
        return postmarkClient.isMailEnabled();
    }

    /**
     * Send a one-off HTML email with file attachments (e.g. the admin CSV export).
     * Returns the real send outcome so the caller can report success/failure.
     */
    public boolean sendWithAttachments(String to, String subject, String htmlBody,
                                       List<EmailAttachment> attachments) {
        return postmarkClient.sendWithAttachments(to, subject, htmlBody, attachments);
    }

    // ─── Transactional flows ───

    public void sendConfirmationEmail(String to, String firstName, String confirmToken) {
        transactionalEmailService.sendConfirmationEmail(to, firstName, confirmToken);
    }

    public void sendWelcomeEmail(String to, String playerName, String teamName) {
        transactionalEmailService.sendWelcomeEmail(to, playerName, teamName);
    }

    public void sendStaffOnboarding(String to, String firstName) {
        transactionalEmailService.sendStaffOnboarding(to, firstName);
    }

    public void sendPasswordResetEmail(String to, String firstName, String resetToken) {
        transactionalEmailService.sendPasswordResetEmail(to, firstName, resetToken);
    }

    public void sendPasswordChangedEmail(String to, String firstName) {
        transactionalEmailService.sendPasswordChangedEmail(to, firstName);
    }

    public void sendAccountLockedEmail(String to, String firstName, int lockoutMinutes) {
        transactionalEmailService.sendAccountLockedEmail(to, firstName, lockoutMinutes);
    }

    public void sendTeamProvisioningEmail(String coachEmail, String teamName, String teamTag,
                                          String tempPassword) {
        transactionalEmailService.sendTeamProvisioningEmail(coachEmail, teamName, teamTag, tempPassword);
    }

    public void sendTeamAddedToExistingCoach(String coachEmail, String teamName, String teamTag) {
        transactionalEmailService.sendTeamAddedToExistingCoach(coachEmail, teamName, teamTag);
    }

    public void sendTeamInterestConfirmation(String to, String contactName, String teamName) {
        transactionalEmailService.sendTeamInterestConfirmation(to, contactName, teamName);
    }

    public void sendEventConfirmation(String to, String playerName, String eventName,
                                       String eventDate, String eventVenue, String teamName) {
        transactionalEmailService.sendEventConfirmation(to, playerName, eventName, eventDate, eventVenue, teamName);
    }

    public void sendNewLoginAlertEmail(String to, String firstName, String deviceLabel, String ipAddress) {
        transactionalEmailService.sendNewLoginAlertEmail(to, firstName, deviceLabel, ipAddress);
    }

    public void sendAdminReply(String to, String recipientName, String originalSubject,
                                String originalMessage, String replyBody) {
        transactionalEmailService.sendAdminReply(to, recipientName, originalSubject, originalMessage, replyBody);
    }

    public void sendPlayerRegistrationNotice(String email, String firstName, String eventName, boolean hasTeam) {
        transactionalEmailService.sendPlayerRegistrationNotice(email, firstName, eventName, hasTeam);
    }

    public void sendTeamRegistrationNotice(String coachEmail, String coachFirstName, String teamName,
                                            String eventName, String status) {
        transactionalEmailService.sendTeamRegistrationNotice(coachEmail, coachFirstName, teamName, eventName, status);
    }

    public void sendAdminDigest(String to, Map<String, String> digestVars) {
        transactionalEmailService.sendAdminDigest(to, digestVars);
    }

    // ─── Broadcast flows ───

    public void sendFreeAgentReminder(String to, String firstName) {
        broadcastEmailService.sendFreeAgentReminder(to, firstName);
    }

    public void sendIncompleteProfileReminder(String to, String firstName) {
        broadcastEmailService.sendIncompleteProfileReminder(to, firstName);
    }

    public void sendCoachesNoPlayersReminder(String to, String coachName, String teamName) {
        broadcastEmailService.sendCoachesNoPlayersReminder(to, coachName, teamName);
    }

    public void sendEventDeadlineReminder(String to, String recipientName, String eventName, String deadline) {
        broadcastEmailService.sendEventDeadlineReminder(to, recipientName, eventName, deadline);
    }

    public void sendPaymentReminder(String to, String firstName) {
        broadcastEmailService.sendPaymentReminder(to, firstName);
    }

    public void sendCustomAdminEmail(String to, String recipientName, String subject, String body) {
        broadcastEmailService.sendCustomAdminEmail(to, recipientName, subject, body);
    }
}
