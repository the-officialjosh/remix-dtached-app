package com.dtached.coach.application.service;

import com.dtached.coach.api.response.CoachTeamRegistrationsResponse;
import com.dtached.registration.application.service.RegistrationService;
import com.dtached.registration.domain.value.RegistrationView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CoachEventRegistrationService} — verifies the summary
 * buckets every payment-status spelling the service is expected to recognise
 * and that the optional {@code paymentStatus} filter narrows rows without
 * distorting the summary counts. Issue #846.
 */
@ExtendWith(MockitoExtension.class)
class CoachEventRegistrationServiceTest {

    @Mock private RegistrationService registrationService;
    @InjectMocks private CoachEventRegistrationService service;

    private static final String EMAIL = "coach@test.com";
    private static final Long TEAM_ID = 100L;

    private RegistrationView.TeamView view(Long id, String paymentStatus) {
        return new RegistrationView.TeamView(
                id, 1L, "Spring Cup", "CONFIRMED", paymentStatus,
                "2026-03-10T12:00:00Z", TEAM_ID, "Blue Dragons",
                10L, "Open", 20L, "Team Entry", false, 12, 8,
                new BigDecimal("500.00"), List.of());
    }

    @Test
    void listForTeam_unfiltered_returnsAllAndSummary() {
        when(registrationService.listForTeam(TEAM_ID, EMAIL)).thenReturn(List.of(
                view(1L, "COMPLETED"),
                view(2L, "PENDING"),
                view(3L, "FAILED"),
                view(4L, "REFUNDED"),
                view(5L, "PARTIALLY_REFUNDED"),
                view(6L, "COMPLETED")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, null);

        assertEquals(6, res.registrations().size());
        CoachTeamRegistrationsResponse.Summary s = res.summary();
        assertEquals(6, s.total());
        assertEquals(2, s.paid(), "COMPLETED counts as paid");
        assertEquals(1, s.pending());
        assertEquals(1, s.failed());
        assertEquals(2, s.refunded(), "REFUNDED and PARTIALLY_REFUNDED both count");
    }

    @Test
    void listForTeam_acceptsAliasesForPaid() {
        when(registrationService.listForTeam(TEAM_ID, EMAIL)).thenReturn(List.of(
                view(1L, "COMPLETED"),
                view(2L, "PAID"),
                view(3L, "SUCCEEDED")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, null);

        assertEquals(3, res.summary().paid(),
                "COMPLETED / PAID / SUCCEEDED must all bucket into paid — payment_status "
                        + "spellings have drifted over time; the dashboard should be lenient");
    }

    @Test
    void listForTeam_withFilter_narrowsRowsButPreservesSummary() {
        when(registrationService.listForTeam(TEAM_ID, EMAIL)).thenReturn(List.of(
                view(1L, "COMPLETED"),
                view(2L, "PENDING"),
                view(3L, "PENDING"),
                view(4L, "REFUNDED")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, "PENDING");

        assertEquals(2, res.registrations().size(),
                "Filter should return only PENDING rows");
        assertEquals(4, res.summary().total(),
                "Summary must reflect the FULL list, not the filtered subset — "
                        + "UI renders whole-team totals even when a filter is active");
        assertEquals(1, res.summary().paid());
        assertEquals(2, res.summary().pending());
        assertEquals(1, res.summary().refunded());
    }

    @Test
    void listForTeam_filterIsCaseInsensitive() {
        when(registrationService.listForTeam(TEAM_ID, EMAIL)).thenReturn(List.of(
                view(1L, "COMPLETED"),
                view(2L, "PENDING")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, "pending");

        assertEquals(1, res.registrations().size());
        assertEquals("PENDING", res.registrations().get(0).paymentStatus());
    }

    @Test
    void listForTeam_blankFilterIsTreatedAsNone() {
        when(registrationService.listForTeam(TEAM_ID, EMAIL)).thenReturn(List.of(
                view(1L, "COMPLETED"),
                view(2L, "PENDING")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, "   ");

        assertEquals(2, res.registrations().size(),
                "Blank/whitespace filter must behave like no filter");
    }

    @Test
    void listForTeam_emptyResult_returnsZeroedSummary() {
        when(registrationService.listForTeam(TEAM_ID, EMAIL)).thenReturn(List.of());

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, null);

        assertTrue(res.registrations().isEmpty());
        assertEquals(0, res.summary().total());
        assertEquals(0, res.summary().paid());
        assertEquals(0, res.summary().pending());
        assertEquals(0, res.summary().failed());
        assertEquals(0, res.summary().refunded());
    }

    @Test
    void listForTeam_unknownStatuses_countTowardTotalOnly() {
        when(registrationService.listForTeam(TEAM_ID, EMAIL)).thenReturn(List.of(
                view(1L, "WEIRD_LEGACY_STATUS"),
                view(2L, null),
                view(3L, "COMPLETED")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, null);

        CoachTeamRegistrationsResponse.Summary s = res.summary();
        assertEquals(3, s.total());
        assertEquals(1, s.paid());
        assertEquals(0, s.pending());
        assertEquals(0, s.failed());
        assertEquals(0, s.refunded(),
                "Unknown or null statuses must not inflate any bucket — total is the only guarantee");
    }
}
