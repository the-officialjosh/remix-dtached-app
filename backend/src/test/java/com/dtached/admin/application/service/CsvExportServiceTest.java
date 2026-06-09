package com.dtached.admin.application.service;

import com.dtached.event.domain.entity.EventPackage;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.event.domain.entity.Field;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.entity.*;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.registration.domain.entity.EventRegistration;
import org.junit.jupiter.api.Test;
import com.dtached.audit.domain.entity.RosterMovement;
import com.dtached.auth.domain.entity.User;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.shared.domain.enums.TeamStaffRole;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

class CsvExportServiceTest {

    private final CsvExportService service = new CsvExportService();

    @Test
    void exportPlayers_shouldReturnHeaderAndRows() {
        Player p1 = Player.builder().id(1L).firstName("John").lastName("Doe").status("FREE_AGENT").build();
        Player p2 = Player.builder().id(2L).firstName("Jane").lastName("Smith").status("ON_TEAM").build();

        String csv = service.exportPlayers(List.of(p1, p2));
        String[] lines = csv.split("\n");

        assertEquals(3, lines.length); // header + 2 rows
        assertTrue(lines[0].startsWith("ID,First Name,Last Name"));
        assertTrue(lines[1].contains("John"));
        assertTrue(lines[2].contains("Jane"));
    }

    @Test
    void exportPlayers_shouldEscapeCommasAndQuotes() {
        Player p = Player.builder().id(1L).firstName("O'Brien, Jr.").lastName("Test\"Name").status("FREE_AGENT").build();

        String csv = service.exportPlayers(List.of(p));
        String[] lines = csv.split("\n");

        // Field with comma should be wrapped in quotes
        assertTrue(lines[1].contains("\"O'Brien, Jr.\""));
        // Field with quote should have doubled quotes
        assertTrue(lines[1].contains("\"Test\"\"Name\""));
    }

    @Test
    void exportPlayers_shouldHandleNullTeam() {
        Player p = Player.builder().id(1L).firstName("Solo").lastName("Player").team(null).status("FREE_AGENT").build();

        String csv = service.exportPlayers(List.of(p));

        assertFalse(csv.contains("null"));
        assertDoesNotThrow(() -> service.exportPlayers(List.of(p)));
    }

    @Test
    void exportTeams_shouldReturnCorrectColumns() {
        Team t = Team.builder().id(1L).name("Lions").type("7v7").status("APPROVED").teamTag("LION0001").build();

        String csv = service.exportTeams(List.of(t));
        String[] lines = csv.split("\n");

        // Header should have 14 columns (invite_code removed)
        assertEquals(14, lines[0].split(",").length);
        assertTrue(lines[1].contains("Lions"));
    }

    @Test
    void exportRegistrations_shouldIncludePackageName() {
        EventPackage pkg = EventPackage.builder().id(1L).name("Basic Entry").price(BigDecimal.valueOf(650)).build();
        TournamentEvent event = TournamentEvent.builder().id(1L).name("Summer Cup").build();
        Team team = Team.builder().id(1L).name("Lions").build();
        EventRegistration reg = EventRegistration.builder()
                .id(1L).event(event).team(team).selectedPackage(pkg)
                .status("PENDING").paymentStatus("UNPAID").build();

        String csv = service.exportRegistrations(List.of(reg));

        assertTrue(csv.contains("Basic Entry"));
        assertTrue(csv.contains("Summer Cup"));
        assertTrue(csv.contains("650"));
    }

    @Test
    void exportPayments_shouldFormatCentsAsDollars() {
        Payment p = Payment.builder().id(1L).amountCents(65000).currency("CAD")
                .paymentType("TEAM_ENTRY").status("COMPLETED").build();

        String csv = service.exportPayments(List.of(p));

        assertTrue(csv.contains("650.00"));
    }

    @Test
    void escapeCsv_shouldHandleNullAndEmpty() {
        assertEquals("", service.escapeCsv(null));
        assertEquals("", service.escapeCsv(""));
        assertEquals("hello", service.escapeCsv("hello"));
    }

    // ── K.11 (#858) — new analytics exports ──

    @Test
    void exportTeamOnboardingRequests_emitsHeaderOnlyForEmpty() {
        String csv = service.exportTeamOnboardingRequests(List.of());
        assertTrue(csv.startsWith("ID,Team Name,"));
        assertEquals(1, csv.split("\n").length);
    }

    @Test
    void exportTeamOnboardingRequests_escapesCommaInTeamName() {
        com.dtached.team.domain.entity.TeamOnboardingRequest r =
                com.dtached.team.domain.entity.TeamOnboardingRequest.builder()
                        .teamName("Alpha, Inc.")
                        .coachFirstName("A").coachLastName("B").coachEmail("a@b.com")
                        .division("Elite").type("7v7").status("APPLIED").build();
        String csv = service.exportTeamOnboardingRequests(List.of(r));
        assertTrue(csv.contains("\"Alpha, Inc.\""));
        assertTrue(csv.contains("APPLIED"));
    }

    @Test
    void exportOpsOverview_emitsHeaderOnlyForEmptyEnvelope() {
        String csv = service.exportOpsOverview(
                com.dtached.admin.api.response.OperationsOverviewDTO.builder().build());
        assertEquals("Widget,Metric,Value\n", csv);
    }

    @Test
    void exportOpsOverview_flattensTeamsRegistrationsAndRoster() {
        var overview = com.dtached.admin.api.response.OperationsOverviewDTO.builder()
                .teams(com.dtached.admin.api.response.TeamOnboardingCountsDTO.builder()
                        .applied(3).approved(10).rejected(1).total(14).build())
                .registrations(com.dtached.admin.api.response.RegistrationCountsDTO.builder()
                        .total(5)
                        .byEvent(List.of(com.dtached.admin.api.response.RegistrationCountsDTO.EventBucket.builder()
                                .eventId(1L).eventName("Spring Cup").count(5L)
                                .byDivision(List.of(
                                        com.dtached.admin.api.response.RegistrationCountsDTO.DivisionBucket.builder()
                                                .divisionId(10L).divisionName("Elite").count(3L).build(),
                                        com.dtached.admin.api.response.RegistrationCountsDTO.DivisionBucket.builder()
                                                .divisionId(null).divisionName(null).count(2L).build()))
                                .build()))
                        .build())
                .roster(com.dtached.admin.api.response.RosterCompletionDTO.builder()
                        .totalRegistrations(5).totalSlotsPurchased(60)
                        .totalSlotsFilled(30).teamsRosterComplete(2)
                        .completionRatio(0.5).build())
                .build();

        String csv = service.exportOpsOverview(overview);

        assertTrue(csv.contains("teams,applied,3"));
        assertTrue(csv.contains("teams,total,14"));
        assertTrue(csv.contains("registrations,total,5"));
        assertTrue(csv.contains("registrations,event:Spring Cup,5"));
        assertTrue(csv.contains("registrations,event:Spring Cup:division:Elite,3"));
        assertTrue(csv.contains("registrations,event:Spring Cup:division:unassigned,2"));
        assertTrue(csv.contains("roster,totalSlotsPurchased,60"));
        assertTrue(csv.contains("roster,completionRatio,0.5000"));
    }

    @Test
    void exportPlayerContacts_shouldIncludeEmailAndEmergencyPhone() {
        User user = User.builder().id(1L).email("jane@example.com").build();
        Team team = Team.builder().id(1L).name("Lions").build();
        Player p = Player.builder().id(1L).user(user).team(team)
                .firstName("Jane").lastName("Smith")
                .emergencyContact("John Smith").emergencyPhone("514-555-0199")
                .status("ON_TEAM").build();

        String csv = service.exportPlayerContacts(List.of(p));
        String[] lines = csv.split("\n");

        // The whole point of this export is contact info the default CSV lacks.
        assertTrue(lines[0].startsWith("Team,First Name,Last Name,Email"));
        assertTrue(lines[0].contains("Emergency Phone"));
        assertTrue(lines[1].contains("jane@example.com"));
        assertTrue(lines[1].contains("514-555-0199"));
        assertTrue(lines[1].contains("Lions"));
    }

    @Test
    void exportPlayerContacts_shouldLabelTeamlessPlayersUnassigned() {
        Player p = Player.builder().id(1L).firstName("Solo").lastName("Player").status("FREE_AGENT").build();

        String csv = service.exportPlayerContacts(List.of(p));
        String[] lines = csv.split("\n");

        assertFalse(csv.contains("null"));
        assertTrue(lines[1].startsWith("Unassigned,"));
    }

    @Test
    void exportRosterHistory_shouldReturnHeaderAndRows() {
        RosterMovement m = RosterMovement.builder()
                .playerId(1L).playerName("Jane Smith")
                .teamId(1L).teamName("Lions")
                .movementType("JOIN").source("INVITE_CODE")
                .performedByName("Coach Carter").build();

        String csv = service.exportRosterHistory(List.of(m));
        String[] lines = csv.split("\n");

        assertEquals(2, lines.length);
        assertTrue(lines[0].startsWith("Player,Team,Movement"));
        assertTrue(lines[1].contains("Jane Smith"));
        assertTrue(lines[1].contains("JOIN"));
    }

    @Test
    void exportCoachContacts_groupsByTeamWithRole() {
        Team team = Team.builder().id(1L).name("Lions").build();
        User u = User.builder().id(1L).email("coach@x.com").firstName("Cara").lastName("Coach").build();
        TeamStaff s = TeamStaff.builder().id(1L).team(team).user(u).role(TeamStaffRole.HEAD_COACH).build();

        String csv = service.exportCoachContacts(List.of(s));
        String[] lines = csv.split("\n");

        assertTrue(lines[0].startsWith("Team,Name,Email,Role"));
        assertTrue(lines[1].contains("Lions"));
        assertTrue(lines[1].contains("coach@x.com"));
        assertTrue(lines[1].contains("HEAD_COACH"));
    }

    @Test
    void exportPeopleContacts_listsRoleNameEmail() {
        User u = User.builder().id(1L).email("p@x.com").firstName("Pat").lastName("Player").role(UserRole.PLAYER).build();

        String csv = service.exportPeopleContacts(List.of(u));
        String[] lines = csv.split("\n");

        assertTrue(lines[0].startsWith("Role,Name,Email"));
        assertTrue(lines[1].contains("PLAYER"));
        assertTrue(lines[1].contains("p@x.com"));
        assertTrue(lines[1].contains("Pat Player"));
    }
}
