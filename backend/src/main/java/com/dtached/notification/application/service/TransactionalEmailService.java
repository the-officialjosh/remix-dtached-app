package com.dtached.notification.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Transactional (one-to-one) email flows: confirmations, welcome emails,
 * password resets, security alerts, team provisioning, event confirmations,
 * admin replies, and the daily admin digest.
 *
 * <p>Each method composes a template name + vars, delegates rendering to
 * {@link EmailTemplateRenderer}, and dispatches on the outbound Postmark
 * stream via {@link PostmarkClient}. Bulk / broadcast-stream flows live in
 * {@link BroadcastEmailService}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionalEmailService {

    private final EmailTemplateRenderer templateRenderer;
    private final PostmarkClient postmarkClient;

    /** Signup email confirmation (24h link). */
    public void sendConfirmationEmail(String to, String firstName, String confirmToken) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "first_name", firstName,
                "confirm_url", templateRenderer.getFrontendUrl() + "/?token=" + confirmToken));
        sendTemplated(to, "Confirm Your Email — Dtached", "email-confirmation", vars);
    }

    /** Welcome email after email is confirmed. */
    public void sendWelcomeEmail(String to, String playerName, String teamName) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "player_name", playerName,
                "team_name", teamName != null ? teamName : "your team",
                "dashboard_url", templateRenderer.getFrontendUrl() + "/dashboard"));
        sendTemplated(to, "Welcome to Dtached, " + playerName + "!", "welcome", vars);
    }

    /** Onboarding email for users newly promoted to the STAFF role. */
    public void sendStaffOnboarding(String to, String firstName) {
        String subject = STAFF_ONBOARDING_SUBJECT;
        String name = firstName != null ? firstName : "there";
        String body = "<div style='font-family:Inter,sans-serif;max-width:520px;margin:auto;padding:32px;"
                + "background:#111;color:#fff;border-radius:16px'>"
                + "<h2 style='color:#f59e0b;margin:0 0 12px'>You're now on the Dtached staff team</h2>"
                + "<p>Hi " + templateRenderer.esc(name) + ",</p>"
                + "<p>An admin has granted you <strong>STAFF</strong> access on Dtached. You can now:</p>"
                + "<ul>"
                + "<li>Verify player identities</li>"
                + "<li>Review coach applications</li>"
                + "<li>Manage livestreams and media uploads</li>"
                + "<li>Monitor platform activity</li>"
                + "</ul>"
                + "<p>Head to <a href='" + templateRenderer.getFrontendUrl() + "/staff' "
                + "style='color:#f59e0b'>your staff dashboard</a> to get started.</p>"
                + "<p style='color:#666;font-size:12px;margin-top:24px'>— The Dtached Team</p>"
                + "</div>";
        postmarkClient.send(to, subject, body);
    }

    public static final String STAFF_ONBOARDING_SUBJECT = "Staff Access Granted — Dtached";

    /** Password reset email (1h link). */
    public void sendPasswordResetEmail(String to, String firstName, String resetToken) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "first_name", firstName,
                "reset_url", templateRenderer.getFrontendUrl() + "/?reset_token=" + resetToken));
        sendTemplated(to, "Reset Your Password — Dtached", "password-reset", vars);
    }

    /** Security notification of password change. */
    public void sendPasswordChangedEmail(String to, String firstName) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "first_name", firstName,
                "dashboard_url", templateRenderer.getFrontendUrl() + "/dashboard"));
        sendTemplated(to, "Password Changed — Dtached", "password-changed", vars);
    }

    /** Account lockout notification after too many failed login attempts. */
    public void sendAccountLockedEmail(String to, String firstName, int lockoutMinutes) {
        String subject = "Account Locked — Dtached";
        String body = "<html><body>"
                + "<p>Hi " + templateRenderer.esc(firstName) + ",</p>"
                + "<p>Your Dtached account has been temporarily locked after multiple failed login attempts. "
                + "It will be automatically unlocked in <strong>" + lockoutMinutes + " minutes</strong>.</p>"
                + "<p>If this wasn't you, we recommend changing your password immediately after the lockout expires.</p>"
                + "<p>— The Dtached Team</p>"
                + "</body></html>";
        postmarkClient.send(to, subject, body);
    }

    /** Team provisioning credentials to a new or existing coach. */
    public void sendTeamProvisioningEmail(String coachEmail, String teamName, String teamTag,
                                          String tempPassword) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "team_name", teamName,
                "team_tag", teamTag,
                "coach_email", coachEmail,
                "temp_password", tempPassword != null ? tempPassword : "",
                "login_url", templateRenderer.getFrontendUrl() + "/login"));
        sendTemplated(coachEmail,
                "Your Team \"" + teamName + "\" Has Been Created — Dtached",
                "team-provisioning", vars);
    }

    /** Team provisioning for an existing coach — no temporary password. */
    public void sendTeamAddedToExistingCoach(String coachEmail, String teamName, String teamTag) {
        sendTeamProvisioningEmail(coachEmail, teamName, teamTag, null);
    }

    /** Team interest form confirmation with account creation nudge. */
    public void sendTeamInterestConfirmation(String to, String contactName, String teamName) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "contact_name", contactName,
                "team_name", teamName,
                "signup_url", templateRenderer.getFrontendUrl() + "/register"));
        sendTemplated(to, "Team Interest Received — Dtached", "team-interest-received", vars);
    }

    /** Event registration confirmation. */
    public void sendEventConfirmation(String to, String playerName, String eventName,
                                       String eventDate, String eventVenue, String teamName) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "player_name", playerName != null ? playerName : "",
                "event_name", eventName,
                "event_date", eventDate,
                "event_venue", eventVenue,
                "team_name", teamName != null ? teamName : "",
                "event_url", templateRenderer.getFrontendUrl() + "/events"));
        sendTemplated(to, "Registration Confirmed — " + eventName, "event-confirmation", vars);
    }

    /** New device login alert. */
    public void sendNewLoginAlertEmail(String to, String firstName, String deviceLabel, String ipAddress) {
        String subject = "⚠️ New Login Detected — Dtached";
        String body = "<div style='font-family:Inter,sans-serif;max-width:500px;margin:auto;padding:30px;background:#111;color:#fff;border-radius:16px'>"
                + "<h2 style='color:#f59e0b'>⚠️ New Login Detected</h2>"
                + "<p>Hi " + (firstName != null ? firstName : "there") + ",</p>"
                + "<p>We noticed a login to your Dtached account from a new device:</p>"
                + "<div style='background:#1a1a1a;padding:16px;border-radius:12px;margin:16px 0'>"
                + "<p style='margin:4px 0'><strong>Device:</strong> " + deviceLabel + "</p>"
                + "<p style='margin:4px 0'><strong>IP Address:</strong> " + ipAddress + "</p>"
                + "</div>"
                + "<p>If this was you, you can ignore this email. If you didn't log in recently, "
                + "please change your password immediately and revoke all sessions from your security settings.</p>"
                + "<p style='color:#666;font-size:12px;margin-top:24px'>— Dtached Security</p>"
                + "</div>";
        postmarkClient.send(to, subject, body);
    }

    /**
     * Admin reply to a support/contact message — uses branded admin-reply template.
     */
    public void sendAdminReply(String to, String recipientName, String originalSubject,
                                String originalMessage, String replyBody) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "recipient_name", recipientName != null ? recipientName : "there",
                "original_subject", originalSubject != null ? originalSubject : "",
                "original_message", originalMessage != null ? originalMessage : "",
                "reply_body", replyBody,
                "dashboard_url", templateRenderer.getFrontendUrl()));
        sendTemplated(to,
                "Re: " + (originalSubject != null ? originalSubject : "Your Dtached Inquiry") + " — Dtached Support",
                "admin-reply", vars);
    }

    /** Notify a player that their event registration was processed by an admin. */
    public void sendPlayerRegistrationNotice(String email, String firstName, String eventName, boolean hasTeam) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "first_name", firstName != null ? firstName : "there",
                "event_name", eventName != null ? eventName : "the event",
                "hasTeam", hasTeam ? "true" : "",
                "dashboard_url", templateRenderer.getFrontendUrl() + "/dashboard"));
        sendTemplated(email, "Your Event Registration on Dtached", "player-registration-notice", vars);
    }

    /** Notify a head coach that their team's event registration was processed by an admin. */
    public void sendTeamRegistrationNotice(String coachEmail, String coachFirstName, String teamName,
                                            String eventName, String status) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "coach_first_name", coachFirstName != null ? coachFirstName : "there",
                "team_name", teamName != null ? teamName : "your team",
                "event_name", eventName != null ? eventName : "the event",
                "status", status != null ? status : "",
                "dashboard_url", templateRenderer.getFrontendUrl() + "/dashboard"));
        sendTemplated(coachEmail, "Your Team Registration on Dtached", "team-registration-notice", vars);
    }

    /** Daily platform digest to an admin. */
    public void sendAdminDigest(String to, Map<String, String> digestVars) {
        digestVars.put("dashboard_url", templateRenderer.getFrontendUrl() + "/admin");
        sendTemplated(to, "Daily Platform Digest — Dtached", "admin-digest", digestVars);
    }

    // ─── Helpers ───

    private boolean sendTemplated(String to, String subject, String templateName,
                                   Map<String, String> vars) {
        String html = templateRenderer.render(templateName, vars);
        return postmarkClient.send(to, subject, html);
    }
}
