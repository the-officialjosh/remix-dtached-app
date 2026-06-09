package com.dtached.admin.application.service;

import com.dtached.audit.application.service.AuditService;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.audit.infrastructure.repository.RosterMovementRepository;
import com.dtached.notification.port.EmailAttachment;
import com.dtached.notification.port.EmailLogPort;
import com.dtached.notification.port.EmailPort;
import com.dtached.notification.port.RecipientResolverPort;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.domain.entity.Team;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Builds and emails the admin "player contact sheet": every player grouped
 * by team with their contact details (email + emergency contact/phone),
 * plus the roster-movement history, delivered to a fixed admin inbox.
 *
 * <p>The send is synchronous so the triggering admin learns in real time
 * whether the mail actually went out. Player data is loaded with a single
 * {@code JOIN FETCH} ({@link PlayerRepository#findAllForContactSheet()}), so
 * the HTML/CSV are built from already-hydrated entities with no per-row
 * lazy loads — no method-level transaction is needed and the external
 * Postmark call never runs inside a DB transaction.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PlayerContactSheetService {

    private final PlayerRepository playerRepository;
    private final RosterMovementRepository rosterMovementRepository;
    private final CsvExportService csvExportService;
    private final EmailPort emailPort;
    private final EmailLogPort emailLogPort;
    private final AuditService auditService;
    private final RecipientResolverPort recipientResolverPort;

    /** Fixed admin inbox the contact sheet is mailed to (env-overridable). */
    @Value("${app.mail.export-recipient:info@dtachedsports.com}")
    private String recipient;

    /** Sorts team-less players last, then by last name. */
    private static final String UNASSIGNED_SORT_KEY = "￿";

    /**
     * Gather all players + roster history, build the email (HTML table +
     * two CSV attachments) and send it to the configured admin inbox.
     *
     * @param adminEmail the authenticated admin's email (for audit/log attribution)
     * @return summary: {@code sent}, {@code recipient}, {@code playerCount},
     *         {@code teamCount}, and {@code reason} when not sent
     */
    public Map<String, Object> emailContactSheet(String adminEmail) {
        Long adminUserId = recipientResolverPort.resolveUserByEmail(adminEmail).getId();

        List<Player> players = new ArrayList<>(playerRepository.findAllForContactSheet());
        players.sort(Comparator
                .comparing(PlayerContactSheetService::teamSortKey, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(p -> p.getLastName() != null ? p.getLastName() : "", String.CASE_INSENSITIVE_ORDER));

        List<RosterMovement> movements = rosterMovementRepository.findAllByOrderByCreatedAtDesc();

        int playerCount = players.size();
        long teamCount = players.stream()
                .map(Player::getTeam)
                .filter(Objects::nonNull)
                .map(Team::getId)
                .distinct()
                .count();

        String stamp = LocalDate.now().toString();
        String subject = "Dtached — Player Contact Sheet (" + stamp + ")";

        // Mail off in this environment (dev): don't pretend it was delivered.
        if (!emailPort.isMailEnabled()) {
            log.info("📧 Contact-sheet export requested by {} but mail is disabled — not sent", adminEmail);
            return Map.of(
                    "sent", false,
                    "reason", "MAIL_DISABLED",
                    "recipient", recipient,
                    "playerCount", playerCount,
                    "teamCount", teamCount);
        }

        String html = buildHtml(players, playerCount, teamCount);
        List<EmailAttachment> attachments = List.of(
                new EmailAttachment("player-contacts-" + stamp + ".csv", "text/csv",
                        csvExportService.exportPlayerContacts(players).getBytes(StandardCharsets.UTF_8)),
                new EmailAttachment("roster-history-" + stamp + ".csv", "text/csv",
                        csvExportService.exportRosterHistory(movements).getBytes(StandardCharsets.UTF_8)));

        boolean sent = emailPort.sendWithAttachments(recipient, subject, html, attachments);

        emailLogPort.logEmail(
                UUID.randomUUID().toString(),
                "player-contact-sheet",
                recipient,
                "Admin Inbox",
                null,
                subject,
                sent ? "SENT" : "FAILED",
                sent ? null : "Send failed",
                adminUserId);

        auditService.logAction("EXPORT", null, "PLAYER_CONTACT_SHEET_EMAIL", adminUserId, null,
                "Player contact sheet (" + playerCount + " players, " + teamCount + " team(s)) emailed to " + recipient);

        return Map.of(
                "sent", sent,
                "recipient", recipient,
                "playerCount", playerCount,
                "teamCount", teamCount);
    }

    private static String teamSortKey(Player p) {
        Team t = p.getTeam();
        return (t != null && t.getName() != null) ? t.getName() : UNASSIGNED_SORT_KEY;
    }

    /**
     * Self-contained dark-themed HTML body with a contact table grouped by
     * team. Built inline (like {@code EmailService}'s other dynamic-body
     * emails) because the table is variable-length and the template engine
     * HTML-escapes injected vars. Per-cell values are escaped here.
     */
    private String buildHtml(List<Player> players, int playerCount, long teamCount) {
        StringBuilder rows = new StringBuilder();
        String currentTeam = null;
        for (Player p : players) {
            String teamLabel = (p.getTeam() != null && p.getTeam().getName() != null)
                    ? p.getTeam().getName() : "Unassigned / Free Agents";
            if (!teamLabel.equals(currentTeam)) {
                currentTeam = teamLabel;
                rows.append("<tr><td colspan=\"4\" style=\"padding:18px 16px 6px;font-weight:700;font-size:13px;")
                        .append("color:#f6d806;text-transform:uppercase;letter-spacing:1px;\">")
                        .append(escHtml(teamLabel)).append("</td></tr>")
                        .append("<tr style=\"background:#27272a;\">")
                        .append(th("Player")).append(th("Email"))
                        .append(th("Emergency Contact")).append(th("Emergency Phone"))
                        .append("</tr>");
            }
            String email = p.getUser() != null ? p.getUser().getEmail() : "";
            String name = (safe(p.getFirstName()) + " " + safe(p.getLastName())).trim();
            rows.append("<tr style=\"border-bottom:1px solid #27272a;\">")
                    .append(td(name)).append(td(email))
                    .append(td(p.getEmergencyContact())).append(td(p.getEmergencyPhone()))
                    .append("</tr>");
        }

        return "<!doctype html><html><body style=\"margin:0;background:#f4f4f5;\">"
                + "<div style=\"max-width:760px;margin:0 auto;background:#18181b;color:#e4e4e7;"
                + "font-family:Arial,Helvetica,sans-serif;\">"
                + "<div style=\"padding:24px;background:#000;\">"
                + "<span style=\"font-weight:900;font-size:18px;color:#f6d806;text-transform:uppercase;"
                + "letter-spacing:2px;\">Dtached</span>"
                + "<div style=\"color:#a1a1aa;font-size:12px;margin-top:4px;\">Player Contact Sheet — "
                + playerCount + " players across " + teamCount + " team(s)</div></div>"
                + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" "
                + "style=\"border-collapse:collapse;font-size:13px;color:#e4e4e7;\">"
                + rows
                + "</table>"
                + "<div style=\"padding:16px 24px;color:#71717a;font-size:11px;\">Generated " + LocalDate.now()
                + ". Full data attached as CSV (contacts + roster history). &copy; "
                + Year.now().getValue() + " Dtached.</div>"
                + "</div></body></html>";
    }

    private String th(String label) {
        return "<th align=\"left\" style=\"padding:6px 16px;font-size:11px;color:#a1a1aa;font-weight:600;\">"
                + escHtml(label) + "</th>";
    }

    private String td(String value) {
        return "<td style=\"padding:8px 16px;\">" + escHtml(value) + "</td>";
    }

    private String safe(String s) {
        return s == null ? "" : s;
    }

    private String escHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
