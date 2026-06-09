package com.dtached.notification.port;

import java.util.Map;

/**
 * Notification-owned port for cross-domain callers that need to send
 * transactional or broadcast emails without importing
 * {@code notification.application.service.EmailService} directly.
 *
 * <p><strong>Scope.</strong> This port exposes the named send methods
 * external callers currently use — confirmations, password flows, team
 * provisioning, event confirmations, admin replies, digest, reminders,
 * etc. Each method wraps a Postmark-backed template render + send and
 * returns {@code void}; send failures are logged inside the adapter and
 * do not surface as exceptions to keep caller flows simple. In-app
 * (bell-icon) notifications use the sibling {@link NotificationPort}.</p>
 *
 * <p><strong>Enforcement.</strong> The
 * {@code com.dtached.architecture.NotificationAclTest} ArchUnit rule bans
 * cross-domain imports of {@code notification.application..} and
 * {@code notification.infrastructure..}. If you need a new templated
 * email, add a method here and implement it in the default adapter —
 * don't reach for {@code EmailService} directly.</p>
 *
 * <p><strong>Design note.</strong> This port is intentionally a fat
 * surface — it mirrors every {@code send*Email} entry point callers
 * already rely on. That's the trade-off for a structural-only migration:
 * a narrower abstraction would force a rewrite of 14 call sites, and
 * that's out of scope for #557.</p>
 */
public interface EmailPort {

    /** Signup email confirmation (24h link). */
    void sendConfirmationEmail(String to, String firstName, String confirmToken);

    /** Password reset email (1h link). */
    void sendPasswordResetEmail(String to, String firstName, String resetToken);

    /** Security notification of password change. */
    void sendPasswordChangedEmail(String to, String firstName);

    /** Account lockout notification after too many failed login attempts. */
    void sendAccountLockedEmail(String to, String firstName, int lockoutMinutes);

    /** New device login alert. */
    void sendNewLoginAlertEmail(String to, String firstName, String deviceLabel, String ipAddress);

    /** Welcome email after email is confirmed. */
    void sendWelcomeEmail(String to, String playerName, String teamName);

    /** Onboarding email for users newly promoted to the STAFF role. */
    void sendStaffOnboarding(String to, String firstName);

    /** Team provisioning credentials for an existing coach (no temp password). */
    void sendTeamAddedToExistingCoach(String coachEmail, String teamName, String teamTag);

    /** Team interest form confirmation with account creation nudge. */
    void sendTeamInterestConfirmation(String to, String contactName, String teamName);

    /** Event registration confirmation. */
    void sendEventConfirmation(String to, String playerName, String eventName,
                               String eventDate, String eventVenue, String teamName);

    /** Admin reply to a support/contact message. */
    void sendAdminReply(String to, String recipientName, String originalSubject,
                        String originalMessage, String replyBody);

    /** Notify a player that their event registration was processed by an admin. */
    void sendPlayerRegistrationNotice(String email, String firstName, String eventName, boolean hasTeam);

    /** Notify a head coach that their team's event registration was processed by an admin. */
    void sendTeamRegistrationNotice(String coachEmail, String coachFirstName, String teamName,
                                    String eventName, String status);

    /** Daily platform digest to an admin. */
    void sendAdminDigest(String to, Map<String, String> digestVars);

    /** Reminder for teamless players to turn on visibility or use an invite code. */
    void sendFreeAgentReminder(String to, String firstName);

    /** Reminder for players with incomplete profiles to finish setup. */
    void sendIncompleteProfileReminder(String to, String firstName);

    /** Reminder for coaches whose approved team has no players yet. */
    void sendCoachesNoPlayersReminder(String to, String coachName, String teamName);

    /** Reminder about an upcoming event registration deadline. */
    void sendEventDeadlineReminder(String to, String recipientName, String eventName, String deadline);

    /** Reminder for players with pending player-card payment. */
    void sendPaymentReminder(String to, String firstName);

    /** Custom admin-authored email to any recipient. */
    void sendCustomAdminEmail(String to, String recipientName, String subject, String body);

    /**
     * True when outbound mail is actually enabled and configured in this
     * environment (mail flag on and a Postmark token present).
     *
     * <p>Exposed so an admin-triggered, synchronous send (e.g. the player
     * contact-sheet export) can report honestly to the operator instead of
     * pretending a no-op was a delivery.</p>
     */
    boolean isMailEnabled();

    /**
     * Send a one-off HTML email with file attachments (e.g. CSV exports).
     *
     * <p>Unlike the templated {@code send*} methods above this returns the
     * real send outcome — {@code true} only if Postmark accepted the
     * message, {@code false} on failure or when mail is disabled — because
     * the caller surfaces success/failure to an admin in real time.</p>
     *
     * @param to          destination address
     * @param subject     subject line
     * @param htmlBody     fully-rendered HTML body (not run through the
     *                    template engine; the caller owns escaping)
     * @param attachments files to attach; may be empty
     * @return {@code true} if delivered, {@code false} otherwise
     */
    boolean sendWithAttachments(String to, String subject, String htmlBody,
                                java.util.List<EmailAttachment> attachments);
}
