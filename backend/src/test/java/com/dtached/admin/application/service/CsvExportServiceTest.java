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
}
