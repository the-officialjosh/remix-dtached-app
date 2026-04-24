package com.dtached.uniform.application.service;

import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniformRosterCsvExporterTest {

    @Mock UniformRequestService requestService;
    @InjectMocks UniformRosterCsvExporter exporter;

    @Test
    void exportRoster_returnsHeaderAndRows() {
        UniformRequest req = buildRequestWithRoster(
                rosterItem("Alice Tremblay", 7, "AM", "AM"),
                rosterItem("Bob Roy", 9, "AL", "AL"));
        when(requestService.getByIdWithRoster(7L)).thenReturn(req);

        String csv = exporter.exportRoster(7L);

        assertThat(csv).startsWith("name,number,jersey_size,shorts_size\n");
        assertThat(csv).contains("Alice Tremblay,7,AM,AM\n");
        assertThat(csv).contains("Bob Roy,9,AL,AL\n");
    }

    @Test
    void exportRoster_escapesNameContainingComma() {
        UniformRequest req = buildRequestWithRoster(
                rosterItem("Chloe, Jr.", 11, "AL", "AL"));
        when(requestService.getByIdWithRoster(7L)).thenReturn(req);

        String csv = exporter.exportRoster(7L);

        // RFC 4180 — a field containing a comma must be quoted.
        assertThat(csv).contains("\"Chloe, Jr.\",11,AL,AL\n");
    }

    @Test
    void exportRoster_handlesNullNumberAsEmptyField() {
        UniformRequest req = buildRequestWithRoster(
                rosterItem("No Number", null, "AM", "AM"));
        when(requestService.getByIdWithRoster(7L)).thenReturn(req);

        String csv = exporter.exportRoster(7L);

        assertThat(csv).contains("No Number,,AM,AM\n");
    }

    @Test
    void escape_quotesFieldsContainingCarriageReturn() {
        // Raw CR would break line parsing for Excel on Mac — the escape
        // predicate must treat \r the same as \n.
        assertThat(UniformRosterCsvExporter.escape("line1\rline2"))
                .isEqualTo("\"line1\rline2\"");
    }

    @Test
    void escape_escapesEmbeddedDoubleQuotes() {
        assertThat(UniformRosterCsvExporter.escape("she said \"hi\""))
                .isEqualTo("\"she said \"\"hi\"\"\"");
    }

    // ────────── helpers ──────────

    private static UniformRequestRosterItem rosterItem(
            String name, Integer number, String jersey, String shorts) {
        return UniformRequestRosterItem.builder()
                .playerName(name)
                .jerseyNumber(number)
                .jerseySize(jersey)
                .shortsSize(shorts)
                .build();
    }

    private static UniformRequest buildRequestWithRoster(UniformRequestRosterItem... items) {
        List<UniformRequestRosterItem> roster = new ArrayList<>();
        for (UniformRequestRosterItem it : items) roster.add(it);
        return UniformRequest.builder()
                .id(7L)
                .status(UniformRequestStatus.PENDING)
                .roster(roster)
                .build();
    }
}
