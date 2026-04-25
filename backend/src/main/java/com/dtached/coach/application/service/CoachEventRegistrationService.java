package com.dtached.coach.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.coach.api.response.CoachTeamRegistrationsResponse;
import com.dtached.coach.api.response.CoachTeamRegistrationsResponse.RegistrationRow;
import com.dtached.coach.api.response.CoachTeamRegistrationsResponse.Summary;
import com.dtached.coach.api.response.RegistrationPaymentDetailDTO;
import com.dtached.event.port.RegistrationPaymentStatus;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.shared.domain.enums.UserRole;
import com.dtached.team.application.service.TeamAuthorizationHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Coach-facing read surface for team event registrations, enriched with per-row
 * payment detail and a aggregate summary (UNPAID / PAID / REFUNDED).
 *
 * <p>Uses a JOIN FETCH query ({@link EventRegistrationRepository#findByTeamIdWithPayment})
 * to load the linked Payment entity in a single round trip, avoiding N+1 queries
 * when the registration list is long.
 *
 * <p>Filtering uses {@link RegistrationPaymentStatus} semantics: UNPAID, PAID,
 * REFUNDED — not Stripe-layer statuses (PENDING / COMPLETED / FAILED).
 *
 * <p>Issue #846.
 */
@Service
@RequiredArgsConstructor
public class CoachEventRegistrationService {

    private final EventRegistrationRepository registrationRepository;
    private final TeamAuthorizationHelper authHelper;

    @Transactional(readOnly = true)
    public CoachTeamRegistrationsResponse listForTeam(Long teamId,
                                                      String actorEmail,
                                                      String paymentStatusFilter) {
        // Authorization: coach must manage this team (or be admin).
        requireAccessToTeam(actorEmail, teamId);

        List<EventRegistration> all = registrationRepository.findByTeamIdWithPayment(teamId);

        Summary summary = summarize(all);

        List<RegistrationRow> rows = toRows(all);

        List<RegistrationRow> filtered;
        if (paymentStatusFilter == null || paymentStatusFilter.isBlank()) {
            filtered = rows;
        } else {
            String wanted = normalize(paymentStatusFilter);
            filtered = rows.stream()
                    .filter(r -> wanted.equals(normalize(r.paymentStatus())))
                    .toList();
        }

        return new CoachTeamRegistrationsResponse(filtered, summary);
    }

    // ─── mapping ──────────────────────────────────────────────────────────────

    private static List<RegistrationRow> toRows(List<EventRegistration> regs) {
        return regs.stream().map(CoachEventRegistrationService::toRow).toList();
    }

    private static RegistrationRow toRow(EventRegistration reg) {
        Payment p = reg.getPayment();
        RegistrationPaymentDetailDTO paymentDetail = p == null ? null :
                new RegistrationPaymentDetailDTO(
                        p.getId(),
                        mapToRegistrationStatus(reg.getPaymentStatus()),
                        p.getAmountCents(),
                        p.getCompletedAt(),
                        p.getRefundedAt(),
                        p.getRefundReason()
                );

        return new RegistrationRow(
                reg.getId(),
                reg.getEvent() != null ? reg.getEvent().getId() : null,
                reg.getEvent() != null ? reg.getEvent().getName() : null,
                reg.getStatus(),
                reg.getPaymentStatus(),
                reg.getRegisteredAt() != null ? reg.getRegisteredAt().toString() : null,
                reg.getTeam() != null ? reg.getTeam().getId() : null,
                reg.getTeam() != null ? reg.getTeam().getName() : null,
                reg.getDivision() != null ? reg.getDivision().getId() : null,
                reg.getDivision() != null ? reg.getDivision().getName() : null,
                reg.getSelectedPackage() != null ? reg.getSelectedPackage().getId() : null,
                reg.getSelectedPackage() != null ? reg.getSelectedPackage().getName() : null,
                reg.getRosterLocked(),
                reg.getPurchasedSlots(),
                reg.getPaidSlots(),
                reg.getSelectedPackage() != null ? reg.getSelectedPackage().getPrice() : null,
                paymentDetail
        );
    }

    /**
     * Map the registration-layer {@code paymentStatus} string to one of the
     * three {@link RegistrationPaymentStatus} enum values: UNPAID, PAID, REFUNDED.
     */
    private static String mapToRegistrationStatus(String rawPaymentStatus) {
        String normalized = normalize(rawPaymentStatus);
        return switch (normalized) {
            case "PAID", "COMPLETED", "SUCCEEDED" -> RegistrationPaymentStatus.PAID.name();
            case "REFUNDED", "PARTIALLY_REFUNDED" -> RegistrationPaymentStatus.REFUNDED.name();
            default -> RegistrationPaymentStatus.UNPAID.name();
        };
    }

    // ─── summary ──────────────────────────────────────────────────────────────

    private static Summary summarize(List<EventRegistration> regs) {
        int total = regs.size();
        int paid = 0;
        int unpaid = 0;
        int refunded = 0;
        for (EventRegistration reg : regs) {
            String status = normalize(reg.getPaymentStatus());
            switch (status) {
                case "PAID", "COMPLETED", "SUCCEEDED" -> paid++;
                case "REFUNDED", "PARTIALLY_REFUNDED"  -> refunded++;
                default -> unpaid++;
            }
        }
        return new Summary(total, paid, unpaid, refunded);
    }

    // ─── auth ─────────────────────────────────────────────────────────────────

    private void requireAccessToTeam(String email, Long teamId) {
        User user = authHelper.requireUser(email);
        if (user.getRole() == UserRole.ADMIN) return;
        authHelper.requireStaffMember(user.getId(), teamId);
    }

    // ─── utils ────────────────────────────────────────────────────────────────

    private static String normalize(String s) {
        return s == null ? "" : s.strip().toUpperCase(Locale.ROOT);
    }
}
