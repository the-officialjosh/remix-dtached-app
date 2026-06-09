package com.dtached.notification.infrastructure.adapter;

import com.dtached.notification.application.service.EmailService;
import com.dtached.notification.port.EmailAttachment;
import com.dtached.notification.port.EmailPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Default {@link EmailPort} adapter, backed by the existing
 * {@link EmailService}.
 *
 * <p>Thin pass-through so {@code EmailService} (and its Postmark
 * client + template cache) stays an implementation detail of the
 * notification module.</p>
 */
@Component
@RequiredArgsConstructor
class DefaultEmailPort implements EmailPort {

    private final EmailService emailService;

    @Override
    public void sendConfirmationEmail(String to, String firstName, String confirmToken) {
        emailService.sendConfirmationEmail(to, firstName, confirmToken);
    }

    @Override
    public void sendPasswordResetEmail(String to, String firstName, String resetToken) {
        emailService.sendPasswordResetEmail(to, firstName, resetToken);
    }

    @Override
    public void sendPasswordChangedEmail(String to, String firstName) {
        emailService.sendPasswordChangedEmail(to, firstName);
    }

    @Override
    public void sendAccountLockedEmail(String to, String firstName, int lockoutMinutes) {
        emailService.sendAccountLockedEmail(to, firstName, lockoutMinutes);
    }

    @Override
    public void sendNewLoginAlertEmail(String to, String firstName, String deviceLabel, String ipAddress) {
        emailService.sendNewLoginAlertEmail(to, firstName, deviceLabel, ipAddress);
    }

    @Override
    public void sendWelcomeEmail(String to, String playerName, String teamName) {
        emailService.sendWelcomeEmail(to, playerName, teamName);
    }

    @Override
    public void sendStaffOnboarding(String to, String firstName) {
        emailService.sendStaffOnboarding(to, firstName);
    }

    @Override
    public void sendTeamAddedToExistingCoach(String coachEmail, String teamName, String teamTag) {
        emailService.sendTeamAddedToExistingCoach(coachEmail, teamName, teamTag);
    }

    @Override
    public void sendTeamInterestConfirmation(String to, String contactName, String teamName) {
        emailService.sendTeamInterestConfirmation(to, contactName, teamName);
    }

    @Override
    public void sendEventConfirmation(String to, String playerName, String eventName,
                                      String eventDate, String eventVenue, String teamName) {
        emailService.sendEventConfirmation(to, playerName, eventName, eventDate, eventVenue, teamName);
    }

    @Override
    public void sendAdminReply(String to, String recipientName, String originalSubject,
                               String originalMessage, String replyBody) {
        emailService.sendAdminReply(to, recipientName, originalSubject, originalMessage, replyBody);
    }

    @Override
    public void sendPlayerRegistrationNotice(String email, String firstName, String eventName, boolean hasTeam) {
        emailService.sendPlayerRegistrationNotice(email, firstName, eventName, hasTeam);
    }

    @Override
    public void sendTeamRegistrationNotice(String coachEmail, String coachFirstName, String teamName,
                                            String eventName, String status) {
        emailService.sendTeamRegistrationNotice(coachEmail, coachFirstName, teamName, eventName, status);
    }

    @Override
    public void sendAdminDigest(String to, Map<String, String> digestVars) {
        emailService.sendAdminDigest(to, digestVars);
    }

    @Override
    public void sendFreeAgentReminder(String to, String firstName) {
        emailService.sendFreeAgentReminder(to, firstName);
    }

    @Override
    public void sendIncompleteProfileReminder(String to, String firstName) {
        emailService.sendIncompleteProfileReminder(to, firstName);
    }

    @Override
    public void sendCoachesNoPlayersReminder(String to, String coachName, String teamName) {
        emailService.sendCoachesNoPlayersReminder(to, coachName, teamName);
    }

    @Override
    public void sendEventDeadlineReminder(String to, String recipientName, String eventName, String deadline) {
        emailService.sendEventDeadlineReminder(to, recipientName, eventName, deadline);
    }

    @Override
    public void sendPaymentReminder(String to, String firstName) {
        emailService.sendPaymentReminder(to, firstName);
    }

    @Override
    public void sendCustomAdminEmail(String to, String recipientName, String subject, String body) {
        emailService.sendCustomAdminEmail(to, recipientName, subject, body);
    }

    @Override
    public boolean isMailEnabled() {
        return emailService.isMailEnabled();
    }

    @Override
    public boolean sendWithAttachments(String to, String subject, String htmlBody,
                                       List<EmailAttachment> attachments) {
        return emailService.sendWithAttachments(to, subject, htmlBody, attachments);
    }
}
