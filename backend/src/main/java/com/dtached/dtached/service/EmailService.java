package com.dtached.dtached.service;

import com.postmarkapp.postmark.Postmark;
import com.postmarkapp.postmark.client.ApiClient;
import com.postmarkapp.postmark.client.data.model.message.Message;
import com.postmarkapp.postmark.client.data.model.message.MessageResponse;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Email service using Postmark API for transactional emails.
 *
 * Set POSTMARK_SERVER_TOKEN and app.mail.enabled=true to send real emails.
 * When disabled, emails are logged to console instead.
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

    // ─── Core send method ───

    /**
     * Send an HTML email via Postmark.
     * Falls back to logging if mail is disabled or token is missing.
     */
    public void send(String to, String subject, String htmlBody) {
        if (!mailEnabled || postmarkToken == null || postmarkToken.isBlank()) {
            log.info("📧 EMAIL (not sent — mail disabled):\n  To: {}\n  Subject: {}", to, subject);
            return;
        }

        try {
            ApiClient client = Postmark.getApiClient(postmarkToken);
            Message message = new Message(
                    fromName + " <" + fromAddress + ">",
                    to,
                    subject,
                    htmlBody
            );
            message.setMessageStream("outbound");
            MessageResponse response = client.deliverMessage(message);
            log.info("📧 EMAIL SENT: To={} Subject={} MessageId={}", to, subject, response.getMessageId());
        } catch (Exception e) {
            log.error("📧 EMAIL FAILED: To={} Subject={} Error={}", to, subject, e.getMessage());
            // Don't throw — email failure should not block user operations
        }
    }

    // ─── Signup Confirmation ───

    public void sendConfirmationEmail(String to, String firstName, String confirmToken) {
        String confirmUrl = frontendUrl + "/?token=" + confirmToken;
        String subject = "Confirm Your Email — Dtached";

        String html = emailWrapper(
                "Welcome to Dtached, " + esc(firstName) + "!",
                "<p style=\"color:#a1a1aa;font-size:15px;line-height:1.6;margin:0 0 24px\">"
                        + "You're almost ready. Confirm your email address to activate your account and join the platform.</p>"
                        + ctaButton("Confirm My Email", confirmUrl)
                        + "<p style=\"color:#71717a;font-size:12px;margin:24px 0 0\">"
                        + "This link expires in 24 hours. If you didn't create a Dtached account, you can safely ignore this email.</p>"
        );

        send(to, subject, html);
    }

    // ─── Password Reset ───

    public void sendPasswordResetEmail(String to, String firstName, String resetToken) {
        String resetUrl = frontendUrl + "/?reset_token=" + resetToken;
        String subject = "Reset Your Password — Dtached";

        String html = emailWrapper(
                "Password Reset Request",
                "<p style=\"color:#a1a1aa;font-size:15px;line-height:1.6;margin:0 0 24px\">"
                        + "Hi " + esc(firstName) + ", we received a request to reset your password. "
                        + "Click the button below to choose a new password.</p>"
                        + ctaButton("Reset Password", resetUrl)
                        + "<p style=\"color:#71717a;font-size:12px;margin:24px 0 0\">"
                        + "This link expires in 1 hour. If you didn't request a password reset, you can safely ignore this email.</p>"
        );

        send(to, subject, html);
    }

    // ─── Team Provisioning ───

    public void sendTeamProvisioningEmail(String coachEmail, String teamName, String teamTag,
                                           String inviteCode, String tempPassword) {
        String subject = "Your Team \"" + teamName + "\" Has Been Created — Dtached";
        String loginUrl = frontendUrl + "/login";

        StringBuilder content = new StringBuilder();
        content.append("<p style=\"color:#a1a1aa;font-size:15px;line-height:1.6;margin:0 0 24px\">")
                .append("You have been designated as the Head Coach for <strong style=\"color:#fff\">")
                .append(esc(teamName)).append("</strong>.</p>");

        // Credentials table
        content.append("<div style=\"background:#18181b;border:1px solid #27272a;border-radius:12px;padding:20px;margin:0 0 24px\">");
        content.append("<p style=\"color:#eab308;font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:2px;margin:0 0 12px\">Your Team Credentials</p>");
        content.append(credentialRow("Team Tag (coaches & managers)", teamTag));
        content.append(credentialRow("Player Invite Code", inviteCode));

        if (tempPassword != null) {
            content.append("<div style=\"border-top:1px solid #27272a;margin:12px 0;padding-top:12px\">");
            content.append(credentialRow("Login Email", coachEmail));
            content.append(credentialRow("Temporary Password", tempPassword));
            content.append("<p style=\"color:#f59e0b;font-size:11px;margin:8px 0 0\">⚠️ You will be asked to change this password on first login.</p>");
            content.append("</div>");
        } else {
            content.append("<p style=\"color:#a1a1aa;font-size:13px;margin:12px 0 0\">You already have a Dtached account. Log in with your existing credentials.</p>");
        }
        content.append("</div>");

        // Instructions
        content.append("<div style=\"background:#18181b;border:1px solid #27272a;border-radius:12px;padding:20px;margin:0 0 24px\">");
        content.append("<p style=\"color:#eab308;font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:2px;margin:0 0 12px\">How It Works</p>");
        content.append("<p style=\"color:#a1a1aa;font-size:13px;line-height:1.8;margin:0\">");
        content.append("• Share the <strong style=\"color:#fff\">Team Tag</strong> with assistant coaches so they can join your staff.<br>");
        content.append("• Share the <strong style=\"color:#fff\">Player Invite Code</strong> with players so they can request to join.<br>");
        content.append("• Log in to your <strong style=\"color:#fff\">Coach Dashboard</strong> to manage your team.</p>");
        content.append("</div>");

        content.append(ctaButton("Log In to Dtached", loginUrl));

        String html = emailWrapper("Team Created: " + esc(teamName), content.toString());
        send(coachEmail, subject, html);
    }

    public void sendTeamAddedToExistingCoach(String coachEmail, String teamName, String teamTag, String inviteCode) {
        sendTeamProvisioningEmail(coachEmail, teamName, teamTag, inviteCode, null);
    }

    // ─── HTML Helpers ───

    private String emailWrapper(String heading, String content) {
        return """
                <!DOCTYPE html>
                <html><head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1.0"></head>
                <body style="margin:0;padding:0;background:#09090b;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif">
                <div style="max-width:560px;margin:0 auto;padding:40px 24px">
                  <!-- Logo -->
                  <div style="text-align:center;margin-bottom:32px">
                    <span style="font-size:24px;font-weight:900;color:#fff;letter-spacing:-1px;font-style:italic;text-transform:uppercase">DTACHED</span>
                  </div>
                  <!-- Card -->
                  <div style="background:#111113;border:1px solid #27272a;border-radius:16px;padding:32px">
                    <h1 style="color:#fff;font-size:22px;font-weight:800;margin:0 0 20px;letter-spacing:-0.5px">%s</h1>
                    %s
                  </div>
                  <!-- Footer -->
                  <div style="text-align:center;margin-top:32px">
                    <p style="color:#52525b;font-size:11px;margin:0">© 2026 Dtached Sports Inc. · Montréal, QC</p>
                  </div>
                </div>
                </body></html>
                """.formatted(heading, content);
    }

    private String ctaButton(String label, String url) {
        return "<div style=\"text-align:center;margin:24px 0\">"
                + "<a href=\"" + url + "\" style=\"display:inline-block;padding:14px 32px;"
                + "background:#eab308;color:#000;font-weight:800;font-size:13px;"
                + "text-transform:uppercase;letter-spacing:2px;text-decoration:none;"
                + "border-radius:12px\">" + label + "</a></div>";
    }

    private String credentialRow(String label, String value) {
        return "<div style=\"display:flex;justify-content:space-between;align-items:center;padding:6px 0\">"
                + "<span style=\"color:#71717a;font-size:13px\">" + label + "</span>"
                + "<span style=\"color:#fff;font-size:14px;font-weight:700;font-family:monospace;background:#27272a;padding:4px 10px;border-radius:6px\">"
                + esc(value) + "</span></div>";
    }

    private String esc(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
