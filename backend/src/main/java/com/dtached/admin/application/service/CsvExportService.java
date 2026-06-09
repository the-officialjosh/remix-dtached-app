package com.dtached.admin.application.service;

import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.team.domain.entity.TeamStaff;
import org.springframework.stereotype.Service;

import java.util.List;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

@Service
public class CsvExportService {

    public String exportPlayers(List<Player> players) {
        StringBuilder sb = new StringBuilder();
        sb.append("ID,First Name,Last Name,DOB,Gender,Position,Jersey Number,Jersey Size,Shorts Size,Team,Status,Verified,City,Province/State,Player Tag,Waiver Status\n");
        for (Player p : players) {
            sb.append(csvRow(
                    p.getId(), p.getFirstName(), p.getLastName(), p.getDob(), p.getGender(),
                    p.getPosition(), p.getNumber(), p.getJerseySize(), p.getShortsSize(),
                    p.getTeam() != null ? p.getTeam().getName() : "",
                    p.getStatus(), p.getIsVerified(), p.getCity(), p.getProvinceState(),
                    p.getPlayerTag(), p.getWaiverStatus()
            ));
        }
        return sb.toString();
    }

    public String exportTeams(List<Team> teams) {
        StringBuilder sb = new StringBuilder();
        sb.append("ID,Name,Type,City,Province/State,Status,Team Tag,GP,W,L,T,PTS,PF,PA\n");
        for (Team t : teams) {
            sb.append(csvRow(
                    t.getId(), t.getName(), t.getType(), t.getCity(), t.getProvinceState(),
                    t.getStatus(), t.getTeamTag(),
                    t.getGp(), t.getWins(), t.getLosses(), t.getTies(),
                    t.getPts(), t.getPf(), t.getPa()
            ));
        }
        return sb.toString();
    }

    public String exportRegistrations(List<EventRegistration> registrations) {
        StringBuilder sb = new StringBuilder();
        sb.append("ID,Event,Team,Division,Package,Package Price,Status,Payment Status,Registered At\n");
        for (EventRegistration r : registrations) {
            sb.append(csvRow(
                    r.getId(),
                    r.getEvent() != null ? r.getEvent().getName() : "",
                    r.getTeam() != null ? r.getTeam().getName() : "",
                    r.getDivision() != null ? r.getDivision().getName() : "",
                    r.getSelectedPackage() != null ? r.getSelectedPackage().getName() : "",
                    r.getSelectedPackage() != null ? r.getSelectedPackage().getPrice() : "",
                    r.getStatus(), r.getPaymentStatus(), r.getRegisteredAt()
            ));
        }
        return sb.toString();
    }

    /**
     * K.11 (#858) — CSV of team onboarding requests.
     * Columns mirror the admin review UI: identifying info, division/type,
     * pipeline status, review timestamp.
     */
    public String exportTeamOnboardingRequests(List<com.dtached.team.domain.entity.TeamOnboardingRequest> requests) {
        StringBuilder sb = new StringBuilder();
        sb.append("ID,Team Name,Coach First Name,Coach Last Name,Coach Email,Coach Phone,City,Province/State,Division,Type,Status,Requested Manager Count,Reviewed At,Created At\n");
        for (var r : requests) {
            sb.append(csvRow(
                    r.getId(), r.getTeamName(),
                    r.getCoachFirstName(), r.getCoachLastName(),
                    r.getCoachEmail(), r.getCoachPhone(),
                    r.getCity(), r.getProvinceState(),
                    r.getDivision(), r.getType(),
                    r.getStatus(), r.getRequestedManagerCount(),
                    r.getReviewedAt(), r.getCreatedAt()
            ));
        }
        return sb.toString();
    }

    /**
     * K.11 (#858) — CSV snapshot of the admin ops overview counters.
     * One row per widget metric for spreadsheet-friendly reporting.
     */
    public String exportOpsOverview(com.dtached.admin.api.response.OperationsOverviewDTO overview) {
        StringBuilder sb = new StringBuilder();
        sb.append("Widget,Metric,Value\n");

        var teams = overview.getTeams();
        if (teams != null) {
            sb.append(csvRow("teams", "applied", teams.getApplied()));
            sb.append(csvRow("teams", "approved", teams.getApproved()));
            sb.append(csvRow("teams", "rejected", teams.getRejected()));
            sb.append(csvRow("teams", "total", teams.getTotal()));
        }

        var regs = overview.getRegistrations();
        if (regs != null) {
            sb.append(csvRow("registrations", "total", regs.getTotal()));
            if (regs.getByEvent() != null) {
                for (var ev : regs.getByEvent()) {
                    String eventLabel = ev.getEventName() == null ? "" : ev.getEventName();
                    sb.append(csvRow("registrations", "event:" + eventLabel, ev.getCount()));
                    if (ev.getByDivision() != null) {
                        for (var d : ev.getByDivision()) {
                            String divLabel = d.getDivisionName() == null ? "unassigned" : d.getDivisionName();
                            sb.append(csvRow("registrations",
                                    "event:" + eventLabel + ":division:" + divLabel,
                                    d.getCount()));
                        }
                    }
                }
            }
        }

        var roster = overview.getRoster();
        if (roster != null) {
            sb.append(csvRow("roster", "totalRegistrations", roster.getTotalRegistrations()));
            sb.append(csvRow("roster", "totalSlotsPurchased", roster.getTotalSlotsPurchased()));
            sb.append(csvRow("roster", "totalSlotsFilled", roster.getTotalSlotsFilled()));
            sb.append(csvRow("roster", "teamsRosterComplete", roster.getTeamsRosterComplete()));
            sb.append(csvRow("roster", "completionRatio",
                    String.format("%.4f", roster.getCompletionRatio())));
        }
        return sb.toString();
    }

    public String exportPayments(List<Payment> payments) {
        StringBuilder sb = new StringBuilder();
        sb.append("ID,User ID,Player ID,Team ID,Amount,Currency,Type,Status,Description,Created At,Completed At\n");
        for (Payment p : payments) {
            sb.append(csvRow(
                    p.getId(),
                    p.getUser() != null ? p.getUser().getId() : null,
                    p.getPlayer() != null ? p.getPlayer().getId() : null,
                    p.getTeam() != null ? p.getTeam().getId() : null,
                    formatCents(p.getAmountCents()), p.getCurrency(),
                    p.getPaymentType(), p.getStatus(), p.getDescription(),
                    p.getCreatedAt(), p.getCompletedAt()
            ));
        }
        return sb.toString();
    }

    /**
     * Per-player contact sheet grouped by team. Includes email (via the
     * linked user) and the emergency contact name + phone — the only phone
     * the app stores. Caller passes players already ordered by team.
     */
    public String exportPlayerContacts(List<Player> players) {
        StringBuilder sb = new StringBuilder();
        sb.append("Team,First Name,Last Name,Email,Emergency Contact,Emergency Phone,Jersey Number,Position,Status,City,Province/State,Waiver Status,Joined\n");
        for (Player p : players) {
            String email = p.getUser() != null ? p.getUser().getEmail() : "";
            sb.append(csvRow(
                    p.getTeam() != null ? p.getTeam().getName() : "Unassigned",
                    p.getFirstName(), p.getLastName(), email,
                    p.getEmergencyContact(), p.getEmergencyPhone(),
                    p.getNumber(), p.getPosition(), p.getStatus(),
                    p.getCity(), p.getProvinceState(), p.getWaiverStatus(),
                    p.getCreatedAt()
            ));
        }
        return sb.toString();
    }

    /** Roster-movement log (joins, releases, transfers) — the "logs" half of the export. */
    public String exportRosterHistory(List<RosterMovement> movements) {
        StringBuilder sb = new StringBuilder();
        sb.append("Player,Team,Movement,From Team,Source,Performed By,When,Notes\n");
        for (RosterMovement m : movements) {
            sb.append(csvRow(
                    m.getPlayerName(), m.getTeamName(), m.getMovementType(),
                    m.getPreviousTeamName(), m.getSource(), m.getPerformedByName(),
                    m.getCreatedAt(), m.getNotes()
            ));
        }
        return sb.toString();
    }

    /** Coach / team-staff contact sheet grouped by team: Team, Name, Email, Role. */
    public String exportCoachContacts(List<TeamStaff> staff) {
        StringBuilder sb = new StringBuilder();
        sb.append("Team,Name,Email,Role\n");
        for (TeamStaff s : staff) {
            User u = s.getUser();
            sb.append(csvRow(
                    s.getTeam() != null ? s.getTeam().getName() : "",
                    u != null ? (nz(u.getFirstName()) + " " + nz(u.getLastName())).trim() : "",
                    u != null ? u.getEmail() : "",
                    s.getRole() != null ? s.getRole().name() : ""));
        }
        return sb.toString();
    }

    /** Flat contact list of every person (any role) for the "All" export: Role, Name, Email. */
    public String exportPeopleContacts(List<User> users) {
        StringBuilder sb = new StringBuilder();
        sb.append("Role,Name,Email\n");
        for (User u : users) {
            sb.append(csvRow(
                    u.getRole() != null ? u.getRole().name() : "UNCONFIRMED",
                    (nz(u.getFirstName()) + " " + nz(u.getLastName())).trim(),
                    u.getEmail()));
        }
        return sb.toString();
    }

    private String nz(String s) {
        return s == null ? "" : s;
    }

    private String csvRow(Object... fields) {
        StringBuilder row = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) row.append(',');
            row.append(escapeCsv(fields[i]));
        }
        row.append('\n');
        return row.toString();
    }

    String escapeCsv(Object value) {
        if (value == null) return "";
        String str = value.toString();
        if (str.contains(",") || str.contains("\"") || str.contains("\n") || str.contains("\r")) {
            return "\"" + str.replace("\"", "\"\"") + "\"";
        }
        return str;
    }

    private String formatCents(Integer cents) {
        if (cents == null) return "0.00";
        return String.format("%.2f", cents / 100.0);
    }
}
