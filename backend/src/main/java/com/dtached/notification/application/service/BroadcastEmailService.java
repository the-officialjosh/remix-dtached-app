package com.dtached.notification.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Broadcast (one-to-many) email flows: reminders, deadline nudges, and
 * custom admin-authored bulk sends. All messages dispatch on the Postmark
 * broadcast stream so Postmark can distinguish them from transactional
 * traffic.
 *
 * <p>Single-recipient transactional flows live in
 * {@link TransactionalEmailService}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BroadcastEmailService {

    private final EmailTemplateRenderer templateRenderer;
    private final PostmarkClient postmarkClient;

    /** Reminder for teamless players to turn on visibility or use an invite code. */
    public void sendFreeAgentReminder(String to, String firstName) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "first_name", firstName != null ? firstName : "there",
                "dashboard_url", templateRenderer.getFrontendUrl() + "/dashboard"));
        sendBroadcastTemplated(to, "Join a Team on Dtached", "free-agent-reminder", vars);
    }

    /** Reminder for players with incomplete profiles to finish setup. */
    public void sendIncompleteProfileReminder(String to, String firstName) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "first_name", firstName != null ? firstName : "there",
                "dashboard_url", templateRenderer.getFrontendUrl() + "/dashboard"));
        sendBroadcastTemplated(to, "Complete Your Player Profile", "incomplete-profile-reminder", vars);
    }

    /** Reminder for coaches whose approved team has no players yet. */
    public void sendCoachesNoPlayersReminder(String to, String coachName, String teamName) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "coach_name", coachName != null ? coachName : "Coach",
                "team_name", teamName != null ? teamName : "your team",
                "dashboard_url", templateRenderer.getFrontendUrl() + "/dashboard"));
        sendBroadcastTemplated(to, "Your Team Needs Players", "coaches-no-players", vars);
    }

    /** Reminder about an upcoming event registration deadline. */
    public void sendEventDeadlineReminder(String to, String recipientName, String eventName, String deadline) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "recipient_name", recipientName != null ? recipientName : "there",
                "event_name", eventName != null ? eventName : "the event",
                "deadline", deadline != null ? deadline : "soon",
                "event_url", templateRenderer.getFrontendUrl() + "/events"));
        sendBroadcastTemplated(to, "Event Registration Deadline Approaching", "event-deadline-reminder", vars);
    }

    /** Reminder for players with pending player-card payment. */
    public void sendPaymentReminder(String to, String firstName) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "first_name", firstName != null ? firstName : "there",
                "dashboard_url", templateRenderer.getFrontendUrl() + "/dashboard"));
        sendBroadcastTemplated(to, "Player Card Payment Pending", "payment-reminder", vars);
    }

    /** Custom admin-authored email to any recipient. */
    public void sendCustomAdminEmail(String to, String recipientName, String subject, String body) {
        Map<String, String> vars = new HashMap<>(Map.of(
                "recipient_name", recipientName != null ? recipientName : "there",
                "body", body != null ? body : "",
                "dashboard_url", templateRenderer.getFrontendUrl()));
        sendBroadcastTemplated(to, subject, "custom-admin-email", vars);
    }

    // ─── Helpers ───

    private boolean sendBroadcastTemplated(String to, String subject, String templateName,
                                            Map<String, String> vars) {
        String html = templateRenderer.render(templateName, vars);
        return postmarkClient.sendBroadcast(to, subject, html);
    }
}
