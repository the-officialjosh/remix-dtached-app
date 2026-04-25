package com.dtached.admin.api.controller;

import com.dtached.admin.api.response.ReconciliationResponse;
import com.dtached.admin.application.service.AdminReconciliationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Standalone MockMvc tests for {@link AdminReconciliationController}.
 *
 * <p>Security (ADMIN role enforcement) is an integration concern tested at the
 * SecurityConfig level; standalone MockMvc bypasses the filter chain. These
 * tests focus on request binding, response shape, and CSV content-type/header.
 *
 * <p>Issue #856.
 */
@ExtendWith(MockitoExtension.class)
class AdminReconciliationControllerTest {

    private MockMvc mvc;

    @Mock
    private AdminReconciliationService service;

    @InjectMocks
    private AdminReconciliationController controller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    // ────────── GET /api/admin/reconciliation ──────────

    @Test
    void reconcile_returns200WithSummary() throws Exception {
        ReconciliationResponse.Row row = new ReconciliationResponse.Row(
                1L, "cs_abc", "pi_abc", 50000, "CAD", "COMPLETED", "TEAM_ENTRY",
                10L, "Spring Cup", "Blue Dragons", "Jane Doe", "jane@test.com",
                LocalDateTime.of(2026, 1, 5, 10, 0),
                LocalDateTime.of(2026, 1, 5, 10, 1),
                null, null
        );
        ReconciliationResponse.Summary summary = new ReconciliationResponse.Summary(
                1, 1, 0, 0, Map.of()
        );
        when(service.reconcile(any(), any(), isNull()))
                .thenReturn(new ReconciliationResponse(List.of(row), summary));

        mvc.perform(get("/api/admin/reconciliation")
                        .param("from", "2026-01-01T00:00:00")
                        .param("to", "2026-12-31T23:59:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalPayments").value(1))
                .andExpect(jsonPath("$.summary.discrepancyCount").value(0))
                .andExpect(jsonPath("$.rows[0].paymentId").value(1))
                .andExpect(jsonPath("$.rows[0].eventName").value("Spring Cup"));
    }

    @Test
    void reconcile_passesStatusFilterToService() throws Exception {
        ReconciliationResponse empty = new ReconciliationResponse(List.of(),
                new ReconciliationResponse.Summary(0, 0, 0, 0, Map.of()));
        when(service.reconcile(any(), any(), eq("PENDING"))).thenReturn(empty);

        mvc.perform(get("/api/admin/reconciliation")
                        .param("from", "2026-01-01T00:00:00")
                        .param("to", "2026-12-31T23:59:00")
                        .param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows").isArray());
    }

    @Test
    void reconcile_includesDiscrepancyTypeInRow() throws Exception {
        ReconciliationResponse.Row discrepant = new ReconciliationResponse.Row(
                2L, null, null, 30000, "CAD", "COMPLETED", "TEAM_ENTRY",
                null, null, null, null, "x@y.com",
                LocalDateTime.of(2026, 3, 1, 9, 0), null, null,
                "UNPROCESSED_EVENT"
        );
        ReconciliationResponse.Summary summary = new ReconciliationResponse.Summary(
                1, 0, 1, 1, Map.of("UNPROCESSED_EVENT", 1)
        );
        when(service.reconcile(any(), any(), isNull()))
                .thenReturn(new ReconciliationResponse(List.of(discrepant), summary));

        mvc.perform(get("/api/admin/reconciliation")
                        .param("from", "2026-01-01T00:00:00")
                        .param("to", "2026-12-31T23:59:00"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rows[0].discrepancyType").value("UNPROCESSED_EVENT"))
                .andExpect(jsonPath("$.summary.discrepancyCount").value(1));
    }

    // ────────── GET /api/admin/reconciliation/export ──────────

    @Test
    void export_returnsCsvContentTypeWithAttachmentHeader() throws Exception {
        String csv = "paymentId,stripeSessionId\n1,cs_abc\n";
        when(service.reconcileCsv(any(), any(), isNull())).thenReturn(csv);

        String body = mvc.perform(get("/api/admin/reconciliation/export")
                        .param("from", "2026-01-01T00:00:00")
                        .param("to", "2026-12-31T23:59:00"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"reconciliation-export.csv\""))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andReturn().getResponse().getContentAsString();

        assertThat(body).isEqualTo(csv);
    }

    @Test
    void export_nonEmptyBody() throws Exception {
        String csv = "paymentId,stripeSessionId\n1,cs_abc\n2,cs_xyz\n";
        when(service.reconcileCsv(any(), any(), isNull())).thenReturn(csv);

        String body = mvc.perform(get("/api/admin/reconciliation/export")
                        .param("from", "2026-01-01T00:00:00")
                        .param("to", "2026-12-31T23:59:00"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).isNotBlank();
        assertThat(body.split("\n").length).isGreaterThan(1);
    }
}
