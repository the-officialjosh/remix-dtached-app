package com.dtached.coach.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.coach.api.response.CoachTeamRegistrationsResponse;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CoachEventRegistrationService} — verifies the summary
 * buckets every payment-status spelling the service is expected to recognise
 * and that the optional {@code paymentStatus} filter narrows rows without
 * distorting the summary counts.
 *
 * <p>Summary uses {@code RegistrationPaymentStatus} semantics:
 * UNPAID | PAID | REFUNDED. There are no PENDING / FAILED buckets here —
 * those are Stripe-layer states, not registration-layer states.
 *
 * <p>Issue #846.
 */
@ExtendWith(MockitoExtension.class)
class CoachEventRegistrationServiceTest {

    @Mock private EventRegistrationRepository registrationRepository;
    @Mock private TeamAuthorizationHelper authHelper;
    @InjectMocks private CoachEventRegistrationService service;

    private static final String EMAIL = "coach@test.com";
    private static final Long TEAM_ID = 100L;

    private User adminUser() {
        User u = new User();
        u.setRole(UserRole.ADMIN);
        return u;
    }

    @BeforeEach
    void setUp() {
        // Stub auth helper so service methods don't fail on user-not-found.
        when(authHelper.requireUser(EMAIL)).thenReturn(adminUser());
    }

    private EventRegistration reg(Long id, String paymentStatus) {
        // Minimal stub — only paymentStatus is read during mapping.
        EventRegistration r = EventRegistration.builder()
                .paymentStatus(paymentStatus)
                .build();
        // Hibernate assigns id on persist; use reflection here would be fragile.
        // We verify summary counts, not ids.
        return r;
    }

    @Test
    void listForTeam_unfiltered_returnsAllAndSummary() {
        when(registrationRepository.findByTeamIdWithPayment(TEAM_ID)).thenReturn(List.of(
                reg(1L, "PAID"),
                reg(2L, "UNPAID"),
                reg(3L, "UNPAID"),
                reg(4L, "REFUNDED")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, null);

        assertEquals(4, res.registrations().size());
        CoachTeamRegistrationsResponse.Summary s = res.summary();
        assertEquals(4, s.totalRegistrations());
        assertEquals(1, s.paid());
        assertEquals(2, s.unpaid());
        assertEquals(1, s.refunded());
    }

    @Test
    void listForTeam_acceptsAliasesForPaid() {
        when(registrationRepository.findByTeamIdWithPayment(TEAM_ID)).thenReturn(List.of(
                reg(1L, "COMPLETED"),
                reg(2L, "PAID"),
                reg(3L, "SUCCEEDED")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, null);

        assertEquals(3, res.summary().paid(),
                "COMPLETED / PAID / SUCCEEDED must all bucket into paid");
    }

    @Test
    void listForTeam_withFilter_narrowsRowsButPreservesSummary() {
        when(registrationRepository.findByTeamIdWithPayment(TEAM_ID)).thenReturn(List.of(
                reg(1L, "PAID"),
                reg(2L, "UNPAID"),
                reg(3L, "UNPAID"),
                reg(4L, "REFUNDED")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, "UNPAID");

        assertEquals(2, res.registrations().size(),
                "Filter should return only UNPAID rows");
        assertEquals(4, res.summary().totalRegistrations(),
                "Summary must reflect the FULL list, not the filtered subset");
        assertEquals(1, res.summary().paid());
        assertEquals(2, res.summary().unpaid());
        assertEquals(1, res.summary().refunded());
    }

    @Test
    void listForTeam_filterIsCaseInsensitive() {
        when(registrationRepository.findByTeamIdWithPayment(TEAM_ID)).thenReturn(List.of(
                reg(1L, "PAID"),
                reg(2L, "UNPAID")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, "paid");

        assertEquals(1, res.registrations().size());
        assertEquals("PAID", res.registrations().get(0).paymentStatus());
    }

    @Test
    void listForTeam_blankFilterIsTreatedAsNone() {
        when(registrationRepository.findByTeamIdWithPayment(TEAM_ID)).thenReturn(List.of(
                reg(1L, "PAID"),
                reg(2L, "UNPAID")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, "   ");

        assertEquals(2, res.registrations().size(),
                "Blank/whitespace filter must behave like no filter");
    }

    @Test
    void listForTeam_emptyResult_returnsZeroedSummary() {
        when(registrationRepository.findByTeamIdWithPayment(TEAM_ID)).thenReturn(List.of());

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, null);

        assertTrue(res.registrations().isEmpty());
        assertEquals(0, res.summary().totalRegistrations());
        assertEquals(0, res.summary().paid());
        assertEquals(0, res.summary().unpaid());
        assertEquals(0, res.summary().refunded());
    }

    @Test
    void listForTeam_refundedAliases_countTowardRefunded() {
        when(registrationRepository.findByTeamIdWithPayment(TEAM_ID)).thenReturn(List.of(
                reg(1L, "REFUNDED"),
                reg(2L, "PARTIALLY_REFUNDED"),
                reg(3L, "PAID")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, null);

        assertEquals(2, res.summary().refunded(),
                "REFUNDED and PARTIALLY_REFUNDED both count toward refunded bucket");
        assertEquals(1, res.summary().paid());
        assertEquals(0, res.summary().unpaid());
    }

    @Test
    void listForTeam_unknownStatuses_countTowardUnpaid() {
        when(registrationRepository.findByTeamIdWithPayment(TEAM_ID)).thenReturn(List.of(
                reg(1L, "WEIRD_LEGACY_STATUS"),
                reg(2L, null),
                reg(3L, "PAID")));

        CoachTeamRegistrationsResponse res = service.listForTeam(TEAM_ID, EMAIL, null);

        CoachTeamRegistrationsResponse.Summary s = res.summary();
        assertEquals(3, s.totalRegistrations());
        assertEquals(1, s.paid());
        assertEquals(2, s.unpaid(),
                "Unknown / null statuses fall into the unpaid bucket");
        assertEquals(0, s.refunded());
    }
}
