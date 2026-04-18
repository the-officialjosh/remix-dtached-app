package com.dtached.notification.application.service;

import com.postmarkapp.postmark.Postmark;
import com.postmarkapp.postmark.client.ApiClient;
import com.postmarkapp.postmark.client.data.model.message.Message;
import com.postmarkapp.postmark.client.data.model.message.MessageResponse;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.HashMap;
import java.util.Map;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * Email service using Postmark API + HTML templates from classpath:/emails/*.html.
 * Templates use {{placeholder}} syntax for variable substitution.
 */
@Service
@Slf4j
public class EmailService {

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${app.mail.from:noreply@dtached.com}")
    private String fromAddress;

    @Value("${app.mail.from-name:Dtached Platform}")
    private String fromName;

    @Value("${app.postmark.server-token:}")
    private String postmarkToken;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    // Cached templates (loaded once on startup)
    private final Map<String, String> templates = new HashMap<>();

    @PostConstruct
    public void loadTemplates() {
        String[] templateNames = {
                "welcome", "email-confirmation", "password-reset",
                "password-changed", "team-provisioning", "team-interest-received",
                "event-confirmation", "admin-reply", "admin-digest",
                "free-agent-reminder", "player-registration-notice",
                "incomplete-profile-reminder", "coaches-no-players",
                "event-deadline-reminder", "payment-reminder", "custom-admin-email"
        };
        for (String name : templateNames) {
            try {
                ClassPathResource resource = new ClassPathResource("emails/" + name + ".html");
                String content = resource.getContentAsString(StandardCharsets.UTF_8);
                templates.put(name, content);
                log.info("📧 Loaded email template: {}", name);
            } catch (IOException e) {
                log.warn("📧 Could not load email template: {} — {}", name, e.getMessage());
            }
        }
    }

    // ─── Core send methods ───

    /**
     * Send a transactional email via Postmark (outbound stream).
     * For one-to-one emails: confirmations, password resets, etc.
     */
    public boolean send(String to, String subject, String htmlBody) {
        return send(to, subject, htmlBody, "outbound");
    }

    /**
     * Send a broadcast/bulk email via Postmark (broadcast stream).
     * For one-to-many emails: reminders, announcements, admin bulk sends.
     */
    public boolean sendBroadcast(String to, String subject, String htmlBody) {
        return send(to, subject, htmlBody, "broadcast");
    }

    /**
     * Core send method with configurable message stream.
     * Falls back to logging if mail is disabled or token is missing.
     */
    private boolean send(String to, String subject, String htmlBody, String stream) {
        if (!mailEnabled || postmarkToken == null || postmarkToken.isBlank()) {
            log.info("📧 EMAIL (not sent — mail disabled):\n  To: {}\n  Subject: {}\n  Stream: {}", to, subject, stream);
            return true;
        }

        try {
            ApiClient client = Postmark.getApiClient(postmarkToken);
            Message message = new Message(
                    fromName + " <" + fromAddress + ">",
                    to,
                    subject,
                    htmlBody
            );
            message.setMessageStream(stream);
            MessageResponse response = client.deliverMessage(message);
            log.info("📧 EMAIL SENT [{}]: To={} Subject={} MessageId={}", stream, to, subject, response.getMessageId());
            return true;
        } catch (Exception e) {
            log.error("📧 EMAIL FAILED [{}]: To={} Subject={} Error={}", stream, to, subject, e.getMessage());
            return false;
        }
    }

    // ─── Templated send helper ───

    /**
     * Common pattern: build vars, render a named template, send via specified stream.
     * Returns the send result (true if sent or mail disabled, false if error).
     */
    private boolean sendTemplated(String to, String subject, String templateName,
                                   Map<String, String> vars, boolean broadcast) {
        String html = render(templateName, vars);
        return broadcast ? sendBroadcast(to, subject, html) : send(to, subject, html);
    }

    // ─── Template rendering ───

    private String render(String templateName, Map<String, String> vars) {
        String template = templates.get(templateName);
        if (template == null) {
            log.error("📧 Template not found: {}", templateName);
            return "<html><body><p>Email template not found.</p></body></html>";
        }

        // Always inject common vars
        vars.putIfAbsent("current_year", String.valueOf(Year.now().getValue()));
        vars.putIfAbsent("logo_url", frontendUrl + "/logo.png");

        String html = template;
        for (Map.Entry<String, String> entry : vars.entrySet()) {
            html = html.replace("{{" + entry.getKey() + "}}", esc(entry.getValue()));
        }

        // Handle simple {{#if var}} / {{/if}} and {{#unless var}} / {{/unless}} blocks
        html = processConditionals(html, vars);

        return html;
    }

    private String processConditionals(String html, Map<String, String> vars) {
        // Process {{#if var}}...{{/if}}
        java.util.regex.Pattern ifPattern = java.util.regex.Pattern.compile(
                "\\{\\{#if (\\w+)\\}\\}(.*?)\\{\\{/if\\}\\}", java.util.regex.Pattern.DOTALL);
        java.util.regex.Matcher ifMatcher = ifPattern.matcher(html);
        StringBuilder sb = new StringBuilder();
        while (ifMatcher.find()) {
            String varName = ifMatcher.group(1);
            String block = ifMatcher.group(2);
            String value = vars.get(varName);
            boolean truthy = value != null && !value.isBlank();
            ifMatcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(truthy ? block : ""));
        }
        ifMatcher.appendTail(sb);
        html = sb.toString();

        // Process {{#unless var}}...{{/unless}}
        java.util.regex.Pattern unlessPattern = java.util.regex.Pattern.compile(
                "\\{\\{#unless (\\w+)\\}\\}(.*?)\\{\\{/unless\\}\\}", java.util.regex.Pattern.DOTALL);
        java.util.regex.Matcher unlessMatcher = unlessPattern.matcher(html);
        sb = new StringBuilder();
        while (unlessMatcher.find()) {
            String varName = unlessMatcher.group(1);
            String block = unlessMatcher.group(2);
            String value = vars.get(varName);
            boolean falsy = value == null || value.isBlank();
            unlessMatcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(falsy ? block : ""));
        }
        unlessMatcher.appendTail(sb);
        return sb.toString();
    }

    // ─── Email Methods ───

    /** Signup email confirmation (24h link). */
    public void sendConfirmationEmail(String to, String firstName, String confirmToken) {
        sendTemplated(to, "Confirm Your Email — Dtached", "email-confirmation",
                new HashMap<>(Map.of(
                        "first_name", firstName,
                        "confirm_url", frontendUrl + "/?token=" + confirmToken)),
                false);
    }

    /** Welcome email after email is confirmed. */
    public void sendWelcomeEmail(String to, String playerName, String teamName) {
        sendTemplated(to, "Welcome to Dtached, " + playerName + "!", "welcome",
                new HashMap<>(Map.of(
                        "player_name", playerName,
                        "team_name", teamName != null ? teamName : "your team",
                        "dashboard_url", frontendUrl + "/dashboard")),
                false);
    }

    /** Password reset email (1h link). */
    public void sendPasswordResetEmail(String to, String firstName, String resetToken) {
        sendTemplated(to, "Reset Your Password — Dtached", "password-reset",
                new HashMap<>(Map.of(
                        "first_name", firstName,
                        "reset_url", frontendUrl + "/?reset_token=" + resetToken)),
                false);
    }

    /** Security notification of password change. */
    public void sendPasswordChangedEmail(String to, String firstName) {
        sendTemplated(to, "Password Changed — Dtached", "password-changed",
                new HashMap<>(Map.of(
                        "first_name", firstName,
                        "dashboard_url", frontendUrl + "/dashboard")),
                false);
    }

    /** Account lockout notification after too many failed login attempts. */
    public void sendAccountLockedEmail(String to, String firstName, int lockoutMinutes) {
        String subject = "Account Locked — Dtached";
        String body = "<html><body>"
                + "<p>Hi " + esc(firstName) + ",</p>"
                + "<p>Your Dtached account has been temporarily locked after multiple failed login attempts. "
                + "It will be automatically unlocked in <strong>" + lockoutMinutes + " minutes</strong>.</p>"
                + "<p>If this wasn't you, we recommend changing your password immediately after the lockout expires.</p>"
                + "<p>— The Dtached Team</p>"
                + "</body></html>";
        send(to, subject, body);
    }

    /** Team provisioning credentials to a new or existing coach. */
    public void sendTeamProvisioningEmail(String coachEmail, String teamName, String teamTag,
                                           String tempPassword) {
        sendTemplated(coachEmail, "Your Team \"" + teamName + "\" Has Been Created — Dtached",
                "team-provisioning",
                new HashMap<>(Map.of(
                        "team_name", teamName,
                        "team_tag", teamTag,
                        "coach_email", coachEmail,
                        "temp_password", tempPassword != null ? tempPassword : "",
                        "login_url", frontendUrl + "/login")),
                false);
    }

    public void sendTeamAddedToExistingCoach(String coachEmail, String teamName, String teamTag) {
        sendTeamProvisioningEmail(coachEmail, teamName, teamTag, null);
    }

    /** Team interest form confirmation with account creation nudge. */
    public void sendTeamInterestConfirmation(String to, String contactName, String teamName) {
        sendTemplated(to, "Team Interest Received — Dtached", "team-interest-received",
                new HashMap<>(Map.of(
                        "contact_name", contactName,
                        "team_name", teamName,
                        "signup_url", frontendUrl + "/register")),
                false);
    }

    /** Event registration confirmation. */
    public void sendEventConfirmation(String to, String playerName, String eventName,
                                       String eventDate, String eventVenue, String teamName) {
        sendTemplated(to, "Registration Confirmed — " + eventName, "event-confirmation",
                new HashMap<>(Map.of(
                        "player_name", playerName != null ? playerName : "",
                        "event_name", eventName,
                        "event_date", eventDate,
                        "event_venue", eventVenue,
                        "team_name", teamName != null ? teamName : "",
                        "event_url", frontendUrl + "/events")),
                false);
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
        send(to, subject, body);
    }

    /**
     * Admin reply to a support/contact message — uses branded admin-reply template.
     */
    public void sendAdminReply(String to, String recipientName, String originalSubject,
                                String originalMessage, String replyBody) {
        sendTemplated(to,
                "Re: " + (originalSubject != null ? originalSubject : "Your Dtached Inquiry") + " — Dtached Support",
                "admin-reply",
                new HashMap<>(Map.of(
                        "recipient_name", recipientName != null ? recipientName : "there",
                        "original_subject", originalSubject != null ? originalSubject : "",
                        "original_message", originalMessage != null ? originalMessage : "",
                        "reply_body", replyBody,
                        "dashboard_url", frontendUrl)),
                false);
    }

    /** Reminder for teamless players to turn on visibility or use an invite code. */
    public void sendFreeAgentReminder(String to, String firstName) {
        sendTemplated(to, "Join a Team on Dtached", "free-agent-reminder",
                new HashMap<>(Map.of(
                        "first_name", firstName != null ? firstName : "there",
                        "dashboard_url", frontendUrl + "/dashboard")),
                true);
    }

    /** Notify a player that their event registration was processed by an admin. */
    public void sendPlayerRegistrationNotice(String email, String firstName, String eventName, boolean hasTeam) {
        sendTemplated(email, "Your Event Registration on Dtached", "player-registration-notice",
                new HashMap<>(Map.of(
                        "first_name", firstName != null ? firstName : "there",
                        "event_name", eventName != null ? eventName : "the event",
                        "hasTeam", hasTeam ? "true" : "",
                        "dashboard_url", frontendUrl + "/dashboard")),
                false);
    }

    public void sendAdminDigest(String to, Map<String, String> digestVars) {
        digestVars.put("dashboard_url", frontendUrl + "/admin");
        sendTemplated(to, "Daily Platform Digest — Dtached", "admin-digest", digestVars, false);
    }

    /** Reminder for players with incomplete profiles to finish setup. */
    public void sendIncompleteProfileReminder(String to, String firstName) {
        sendTemplated(to, "Complete Your Player Profile", "incomplete-profile-reminder",
                new HashMap<>(Map.of(
                        "first_name", firstName != null ? firstName : "there",
                        "dashboard_url", frontendUrl + "/dashboard")),
                true);
    }

    /** Reminder for coaches whose approved team has no players yet. */
    public void sendCoachesNoPlayersReminder(String to, String coachName, String teamName) {
        sendTemplated(to, "Your Team Needs Players", "coaches-no-players",
                new HashMap<>(Map.of(
                        "coach_name", coachName != null ? coachName : "Coach",
                        "team_name", teamName != null ? teamName : "your team",
                        "dashboard_url", frontendUrl + "/dashboard")),
                true);
    }

    /** Reminder about an upcoming event registration deadline. */
    public void sendEventDeadlineReminder(String to, String recipientName, String eventName, String deadline) {
        sendTemplated(to, "Event Registration Deadline Approaching", "event-deadline-reminder",
                new HashMap<>(Map.of(
                        "recipient_name", recipientName != null ? recipientName : "there",
                        "event_name", eventName != null ? eventName : "the event",
                        "deadline", deadline != null ? deadline : "soon",
                        "event_url", frontendUrl + "/events")),
                true);
    }

    /** Reminder for players with pending player-card payment. */
    public void sendPaymentReminder(String to, String firstName) {
        sendTemplated(to, "Player Card Payment Pending", "payment-reminder",
                new HashMap<>(Map.of(
                        "first_name", firstName != null ? firstName : "there",
                        "dashboard_url", frontendUrl + "/dashboard")),
                true);
    }

    /** Custom admin-authored email to any recipient. */
    public void sendCustomAdminEmail(String to, String recipientName, String subject, String body) {
        sendTemplated(to, subject, "custom-admin-email",
                new HashMap<>(Map.of(
                        "recipient_name", recipientName != null ? recipientName : "there",
                        "body", body != null ? body : "",
                        "dashboard_url", frontendUrl)),
                true);
    }

    // ─── Helpers ───

    private String esc(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
