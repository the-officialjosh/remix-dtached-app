package com.dtached.dtached.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Email service for platform transactional emails.
 *
 * Currently logs emails to console (no SMTP configured).
 * When ready, configure SendGrid SMTP in application.yml:
 *
 *   spring.mail.host=smtp.sendgrid.net
 *   spring.mail.port=587
 *   spring.mail.username=apikey
 *   spring.mail.password=${SENDGRID_API_KEY}
 *   spring.mail.properties.mail.smtp.auth=true
 *   spring.mail.properties.mail.smtp.starttls.enable=true
 *   app.mail.enabled=true
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.mail.from:noreply@dtached.com}")
    private String fromAddress;

    @Value("${app.mail.from-name:Dtached Platform}")
    private String fromName;

    /**
     * Send a plain-text email.
     * If mail is not enabled, logs the email content instead.
     */
    public void send(String to, String subject, String body) {
        if (!mailEnabled) {
            log.info("📧 EMAIL (not sent — mail disabled):\n  To: {}\n  Subject: {}\n  Body:\n{}", to, subject, body);
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromName + " <" + fromAddress + ">");
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            log.info("📧 EMAIL SENT: To={} Subject={}", to, subject);
        } catch (Exception e) {
            log.error("📧 EMAIL FAILED: To={} Subject={} Error={}", to, subject, e.getMessage());
            // Don't throw — email failure should not block provisioning
        }
    }

    /**
     * Send team provisioning credentials to a new coach.
     */
    public void sendTeamProvisioningEmail(String coachEmail, String teamName, String teamTag,
                                           String inviteCode, String tempPassword) {
        StringBuilder body = new StringBuilder();
        body.append("Welcome to Dtached!\n\n");
        body.append("You have been designated as the Head Coach for team: ").append(teamName).append("\n\n");
        body.append("─── Your Team Credentials ───\n\n");
        body.append("Team Tag (for coaches & managers): ").append(teamTag).append("\n");
        body.append("Player Invite Code (for players):  ").append(inviteCode).append("\n\n");

        if (tempPassword != null) {
            body.append("─── Your Login ───\n\n");
            body.append("Email: ").append(coachEmail).append("\n");
            body.append("Temporary Password: ").append(tempPassword).append("\n");
            body.append("⚠️  You will be asked to change this password on first login.\n\n");
        } else {
            body.append("You already have a Dtached account. Log in with your existing credentials.\n\n");
        }

        body.append("─── How It Works ───\n\n");
        body.append("• Share the Team Tag with assistant coaches and managers so they can join your team's admin staff.\n");
        body.append("• Share the Player Invite Code with players so they can request to join your roster.\n");
        body.append("• Once logged in, go to your Coach Dashboard to manage your team.\n\n");
        body.append("— Dtached Platform");

        send(coachEmail, "Your Team \"" + teamName + "\" Has Been Created — Dtached", body.toString());
    }

    /**
     * Send team provisioning notification to an existing coach user.
     */
    public void sendTeamAddedToExistingCoach(String coachEmail, String teamName, String teamTag, String inviteCode) {
        sendTeamProvisioningEmail(coachEmail, teamName, teamTag, inviteCode, null);
    }
}
