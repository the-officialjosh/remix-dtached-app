package com.dtached.uniform.api.controller;

import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformFactoryPdfService;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestRosterItem;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminUniformRequestControllerTest {

    private MockMvc mvc;

    @Mock UniformRequestService service;
    @Mock UniformRequestMapper mapper;
    @Mock UniformFactoryPdfService pdfService;
    @InjectMocks AdminUniformRequestController controller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    // ────────── factory PDF ──────────

    @Test
    void factoryPdf_returnsPdfBytesWithAttachmentHeader() throws Exception {
        byte[] pdf = new byte[] {0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E, 0x37};
        when(pdfService.renderFactoryPdf(anyLong())).thenReturn(pdf);

        mvc.perform(get("/api/admin/uniform-requests/7/factory-pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"uniform-request-7.pdf\""))
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(pdf));
    }

    // ────────── roster CSV ──────────

    @Test
    void rosterCsv_returnsHeaderAndRows() throws Exception {
        UniformRequest req = buildRequestWithRoster(
                rosterItem("Alice Tremblay", 7, "AM", "AM"),
                rosterItem("Bob Roy", 9, "AL", "AL"));
        when(service.getByIdWithRoster(7L)).thenReturn(req);

        String body = mvc.perform(get("/api/admin/uniform-requests/7/roster.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"uniform-roster-7.csv\""))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).startsWith("name,number,jersey_size,shorts_size\n");
        assertThat(body).contains("Alice Tremblay,7,AM,AM\n");
        assertThat(body).contains("Bob Roy,9,AL,AL\n");
    }

    @Test
    void rosterCsv_escapesNameContainingComma() throws Exception {
        UniformRequest req = buildRequestWithRoster(
                rosterItem("Chloe, Jr.", 11, "AL", "AL"));
        when(service.getByIdWithRoster(7L)).thenReturn(req);

        String body = mvc.perform(get("/api/admin/uniform-requests/7/roster.csv"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // RFC 4180 — a field containing a comma must be quoted.
        assertThat(body).contains("\"Chloe, Jr.\",11,AL,AL\n");
    }

    @Test
    void rosterCsv_handlesNullNumberAsEmptyField() throws Exception {
        UniformRequest req = buildRequestWithRoster(
                rosterItem("No Number", null, "AM", "AM"));
        when(service.getByIdWithRoster(7L)).thenReturn(req);

        String body = mvc.perform(get("/api/admin/uniform-requests/7/roster.csv"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).contains("No Number,,AM,AM\n");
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
