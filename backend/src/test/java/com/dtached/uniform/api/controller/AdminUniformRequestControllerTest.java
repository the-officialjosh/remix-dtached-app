package com.dtached.uniform.api.controller;

import com.dtached.uniform.api.mapper.UniformRequestMapper;
import com.dtached.uniform.application.service.UniformFactoryPdfService;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.application.service.UniformRosterCsvExporter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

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
    @Mock UniformRosterCsvExporter csvExporter;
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
    void rosterCsv_delegatesToExporterAndSetsAttachmentHeaders() throws Exception {
        String csv = "name,number,jersey_size,shorts_size\nAlice Tremblay,7,AM,AM\n";
        when(csvExporter.exportRoster(7L)).thenReturn(csv);

        String body = mvc.perform(get("/api/admin/uniform-requests/7/roster.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"uniform-roster-7.csv\""))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).isEqualTo(csv);
    }
}
