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
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.shared.domain.enums.UserRole;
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
    private final TeamStaffRepository teamStaffRepository;
    private final UserRepository userRepository;

    /** Fixed admin inbox the contact sheet is mailed to (env-overridable). */
    @Value("${app.mail.export-recipient:info@dtachedsports.com}")
    private String recipient;

    /** Sorts team-less players last, then by last name. */
    private static final String UNASSIGNED_SORT_KEY = "￿";

    /** Players sheet — kept for the back-compat {@code /players/email} endpoint. */
    public Map<String, Object> emailContactSheet(String adminEmail) {
        return emailContactSheet(adminEmail, "players");
    }

    /**
     * Gather the people in {@code segment} (players / coaches / all), build the
     * email (HTML table + CSV attachment[s]) and send it to the configured admin
     * inbox. The fetch-join queries hydrate everything, so the HTML/CSV are built
     * from already-loaded entities and the external Postmark call never runs
     * inside a DB transaction.
     *
     * @return summary: {@code sent}, {@code recipient}, {@code segment},
     *         {@code count}, and {@code reason} when not sent
     */
    public Map<String, Object> emailContactSheet(String adminEmail, String segment) {
        Long adminUserId = recipientResolverPort.resolveUserByEmail(adminEmail).getId();
        String seg = segment == null ? "players" : segment.trim().toLowerCase();
        return switch (seg) {
            case "coaches" -> emailCoaches(adminEmail, adminUserId);
            case "all" -> emailAllPeople(adminEmail, adminUserId);
            default -> emailPlayers(adminEmail, adminUserId);
        };
    }

    private Map<String, Object> emailPlayers(String adminEmail, Long adminUserId) {
        List<Player> players = new ArrayList<>(playerRepository.findAllForContactSheet());
        players.sort(Comparator
                .comparing(PlayerContactSheetService::teamSortKey, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(p -> p.getLastName() != null ? p.getLastName() : "", String.CASE_INSENSITIVE_ORDER));
        List<RosterMovement> movements = rosterMovementRepository.findAllByOrderByCreatedAtDesc();

        int playerCount = players.size();
        long teamCount = players.stream().map(Player::getTeam).filter(Objects::nonNull)
                .map(Team::getId).distinct().count();
        String stamp = LocalDate.now().toString();
        String html = buildPlayerHtml(players, playerCount, teamCount);
        List<EmailAttachment> attachments = List.of(
                new EmailAttachment("player-contacts-" + stamp + ".csv", "text/csv",
                        csvExportService.exportPlayerContacts(players).getBytes(StandardCharsets.UTF_8)),
                new EmailAttachment("roster-history-" + stamp + ".csv", "text/csv",
                        csvExportService.exportRosterHistory(movements).getBytes(StandardCharsets.UTF_8)));
        return send(adminEmail, adminUserId, "players", "PLAYER_CONTACT_SHEET_EMAIL",
                "Dtached — Player Contact Sheet (" + stamp + ")", html, attachments, playerCount,
                "Player contact sheet (" + playerCount + " players, " + teamCount + " team(s))");
    }

    private Map<String, Object> emailCoaches(String adminEmail, Long adminUserId) {
        List<TeamStaff> staff = new ArrayList<>(teamStaffRepository.findAllWithUserAndTeam());
        staff.sort(Comparator
                .comparing(PlayerContactSheetService::staffTeamSortKey, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(s -> s.getUser() != null && s.getUser().getLastName() != null
                        ? s.getUser().getLastName() : "", String.CASE_INSENSITIVE_ORDER));
        int coachCount = staff.size();
        long teamCount = staff.stream().map(TeamStaff::getTeam).filter(Objects::nonNull)
                .map(Team::getId).distinct().count();
        String stamp = LocalDate.now().toString();
        String html = buildCoachHtml(staff, coachCount, teamCount);
        List<EmailAttachment> attachments = List.of(
                new EmailAttachment("coach-contacts-" + stamp + ".csv", "text/csv",
                        csvExportService.exportCoachContacts(staff).getBytes(StandardCharsets.UTF_8)));
        return send(adminEmail, adminUserId, "coaches", "COACH_CONTACT_SHEET_EMAIL",
                "Dtached — Coach Contact Sheet (" + stamp + ")", html, attachments, coachCount,
                "Coach contact sheet (" + coachCount + " staff, " + teamCount + " team(s))");
    }

    private Map<String, Object> emailAllPeople(String adminEmail, Long adminUserId) {
        List<User> users = new ArrayList<>(userRepository.findAll());
        users.sort(Comparator
                .comparing((User u) -> roleLabel(u.getRole()), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(u -> u.getLastName() != null ? u.getLastName() : "", String.CASE_INSENSITIVE_ORDER));
        int peopleCount = users.size();
        String stamp = LocalDate.now().toString();
        String html = buildPeopleHtml(users, peopleCount);
        List<EmailAttachment> attachments = List.of(
                new EmailAttachment("people-contacts-" + stamp + ".csv", "text/csv",
                        csvExportService.exportPeopleContacts(users).getBytes(StandardCharsets.UTF_8)));
        return send(adminEmail, adminUserId, "all", "ALL_PEOPLE_CONTACT_SHEET_EMAIL",
                "Dtached — All People Contact Sheet (" + stamp + ")", html, attachments, peopleCount,
                "All-people contact sheet (" + peopleCount + " people)");
    }

    /** Common send + email-log + audit + result-map for every segment. */
    private Map<String, Object> send(String adminEmail, Long adminUserId, String segment, String auditAction,
                                     String subject, String html, List<EmailAttachment> attachments,
                                     int count, String auditDescription) {
        if (!emailPort.isMailEnabled()) {
            log.info("📧 {} contact-sheet export requested by {} but mail is disabled — not sent", segment, adminEmail);
            return Map.of("sent", false, "reason", "MAIL_DISABLED",
                    "recipient", recipient, "segment", segment, "count", count);
        }
        boolean sent = emailPort.sendWithAttachments(recipient, subject, html, attachments);
        emailLogPort.logEmail(UUID.randomUUID().toString(), segment + "-contact-sheet", recipient,
                "Admin Inbox", null, subject, sent ? "SENT" : "FAILED", sent ? null : "Send failed", adminUserId);
        auditService.logAction("EXPORT", null, auditAction, adminUserId, null,
                auditDescription + " emailed to " + recipient);
        return Map.of("sent", sent, "recipient", recipient, "segment", segment, "count", count);
    }

    private static String teamSortKey(Player p) {
        Team t = p.getTeam();
        return (t != null && t.getName() != null) ? t.getName() : UNASSIGNED_SORT_KEY;
    }

    private static String staffTeamSortKey(TeamStaff s) {
        Team t = s.getTeam();
        return (t != null && t.getName() != null) ? t.getName() : UNASSIGNED_SORT_KEY;
    }

    private static String roleLabel(UserRole role) {
        return role != null ? role.name() : "UNCONFIRMED";
    }

    /**
     * Self-contained dark-themed HTML body with a contact table grouped by
     * team. Built inline (like {@code EmailService}'s other dynamic-body
     * emails) because the table is variable-length and the template engine
     * HTML-escapes injected vars. Per-cell values are escaped here.
     */
    private String buildPlayerHtml(List<Player> players, int playerCount, long teamCount) {
        StringBuilder rows = new StringBuilder();
        String currentTeam = null;
        for (Player p : players) {
            String teamLabel = (p.getTeam() != null && p.getTeam().getName() != null)
                    ? p.getTeam().getName() : "Unassigned / Free Agents";
            if (!teamLabel.equals(currentTeam)) {
                currentTeam = teamLabel;
                rows.append(groupHeader(teamLabel, 4))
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
        return wrapHtml("Player Contact Sheet — " + playerCount + " players across " + teamCount + " team(s)",
                rows.toString());
    }

    private String buildCoachHtml(List<TeamStaff> staff, int coachCount, long teamCount) {
        StringBuilder rows = new StringBuilder();
        String currentTeam = null;
        for (TeamStaff s : staff) {
            String teamLabel = (s.getTeam() != null && s.getTeam().getName() != null)
                    ? s.getTeam().getName() : "Unassigned";
            if (!teamLabel.equals(currentTeam)) {
                currentTeam = teamLabel;
                rows.append(groupHeader(teamLabel, 3))
                        .append("<tr style=\"background:#27272a;\">")
                        .append(th("Coach")).append(th("Email")).append(th("Role"))
                        .append("</tr>");
            }
            User u = s.getUser();
            String name = u != null ? (safe(u.getFirstName()) + " " + safe(u.getLastName())).trim() : "";
            rows.append("<tr style=\"border-bottom:1px solid #27272a;\">")
                    .append(td(name)).append(td(u != null ? u.getEmail() : ""))
                    .append(td(s.getRole() != null ? s.getRole().name() : ""))
                    .append("</tr>");
        }
        return wrapHtml("Coach Contact Sheet — " + coachCount + " staff across " + teamCount + " team(s)",
                rows.toString());
    }

    private String buildPeopleHtml(List<User> users, int peopleCount) {
        StringBuilder rows = new StringBuilder();
        String currentRole = null;
        for (User u : users) {
            String label = roleLabel(u.getRole());
            if (!label.equals(currentRole)) {
                currentRole = label;
                rows.append(groupHeader(label, 2))
                        .append("<tr style=\"background:#27272a;\">")
                        .append(th("Name")).append(th("Email"))
                        .append("</tr>");
            }
            String name = (safe(u.getFirstName()) + " " + safe(u.getLastName())).trim();
            rows.append("<tr style=\"border-bottom:1px solid #27272a;\">")
                    .append(td(name)).append(td(u.getEmail()))
                    .append("</tr>");
        }
        return wrapHtml("All People Contact Sheet — " + peopleCount + " people", rows.toString());
    }

    private String groupHeader(String label, int colspan) {
        return "<tr><td colspan=\"" + colspan + "\" style=\"padding:18px 16px 6px;font-weight:700;font-size:13px;"
                + "color:#f6d806;text-transform:uppercase;letter-spacing:1px;\">" + escHtml(label) + "</td></tr>";
    }

    /** Branded dark-themed email wrapper around a pre-built table-rows string. */
    private String wrapHtml(String subtitle, String rowsHtml) {
        return "<!doctype html><html><body style=\"margin:0;background:#f4f4f5;\">"
                + "<div style=\"max-width:760px;margin:0 auto;background:#18181b;color:#e4e4e7;"
                + "font-family:Arial,Helvetica,sans-serif;\">"
                + "<div style=\"padding:24px;background:#000;\">"
                + "<span style=\"font-weight:900;font-size:18px;color:#f6d806;text-transform:uppercase;"
                + "letter-spacing:2px;\">Dtached</span>"
                + "<div style=\"color:#a1a1aa;font-size:12px;margin-top:4px;\">" + escHtml(subtitle) + "</div></div>"
                + "<table role=\"presentation\" width=\"100%\" cellspacing=\"0\" cellpadding=\"0\" "
                + "style=\"border-collapse:collapse;font-size:13px;color:#e4e4e7;\">"
                + rowsHtml
                + "</table>"
                + "<div style=\"padding:16px 24px;color:#71717a;font-size:11px;\">Generated " + LocalDate.now()
                + ". Full data attached as CSV. &copy; " + Year.now().getValue() + " Dtached.</div>"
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
