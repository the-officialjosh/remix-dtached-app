package com.dtached.admin.application.service;

import com.dtached.admin.api.response.ReconciliationResponse;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Computes the admin reconciliation read model (issue #856).
 *
 * <p>Reads the {@link Payment} window in {@code [from, to]}, joins each row to
 * its linked {@link EventRegistration} (for event/team context), and tags the
 * row with a {@code discrepancyType} when it fails one of the invariants.
 *
 * <p>Lives in the admin module because only admins consume this — no cross-module
 * ACL boundary is crossed; payment + registration repositories are available
 * directly to admin services (unlike e.g. {@code event.infrastructure.repository}).
 */
@Service
@RequiredArgsConstructor
public class AdminReconciliationService {

    private static final Set<String> REGISTRATION_PAYMENT_TYPES = Set.of(
            "TEAM_ENTRY",
            "INDIVIDUAL_REGISTRATION",
            "PACKAGE_UPGRADE"
    );

    private final PaymentRepository paymentRepository;
    private final EventRegistrationRepository eventRegistrationRepository;

    @Transactional(readOnly = true)
    public ReconciliationResponse reconcile(LocalDateTime from, LocalDateTime to, String statusFilter) {
        List<Payment> window = paymentRepository.findByCreatedAtBetween(from, to);
        List<Payment> filtered = statusFilter == null || statusFilter.isBlank()
                ? window
                : window.stream()
                        .filter(p -> statusFilter.equalsIgnoreCase(p.getStatus()))
                        .toList();

        Map<Long, EventRegistration> regsById = loadRegistrations(filtered);

        List<ReconciliationResponse.Row> rows = filtered.stream()
                .map(p -> toRow(p, p.getEventRegistrationId() == null ? null : regsById.get(p.getEventRegistrationId())))
                .toList();

        return new ReconciliationResponse(rows, summarize(rows));
    }

    @Transactional(readOnly = true)
    public String reconcileCsv(LocalDateTime from, LocalDateTime to, String statusFilter) {
        ReconciliationResponse model = reconcile(from, to, statusFilter);
        StringBuilder sb = new StringBuilder();
        sb.append("paymentId,stripeSessionId,stripePaymentIntentId,amountCents,currency,status,")
          .append("paymentType,eventRegistrationId,eventName,teamName,playerName,userEmail,")
          .append("createdAt,completedAt,refundedAt,discrepancyType\n");
        for (ReconciliationResponse.Row r : model.rows()) {
            sb.append(csv(r.paymentId())).append(',')
              .append(csv(r.stripeSessionId())).append(',')
              .append(csv(r.stripePaymentIntentId())).append(',')
              .append(csv(r.amountCents())).append(',')
              .append(csv(r.currency())).append(',')
              .append(csv(r.status())).append(',')
              .append(csv(r.paymentType())).append(',')
              .append(csv(r.eventRegistrationId())).append(',')
              .append(csv(r.eventName())).append(',')
              .append(csv(r.teamName())).append(',')
              .append(csv(r.playerName())).append(',')
              .append(csv(r.userEmail())).append(',')
              .append(csv(r.createdAt())).append(',')
              .append(csv(r.completedAt())).append(',')
              .append(csv(r.refundedAt())).append(',')
              .append(csv(r.discrepancyType())).append('\n');
        }
        return sb.toString();
    }

    private Map<Long, EventRegistration> loadRegistrations(List<Payment> payments) {
        List<Long> ids = payments.stream()
                .map(Payment::getEventRegistrationId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) return Map.of();
        return eventRegistrationRepository.findAllByIdWithEventTeamPackage(ids).stream()
                .collect(Collectors.toMap(EventRegistration::getId, r -> r));
    }

    private ReconciliationResponse.Row toRow(Payment p, EventRegistration reg) {
        String eventName = reg != null && reg.getEvent() != null ? reg.getEvent().getName() : null;
        String teamName = resolveTeamName(p, reg);
        String playerName = resolvePlayerName(p);
        String userEmail = p.getUser() != null ? p.getUser().getEmail() : null;
        String discrepancyType = detectDiscrepancy(p);

        return new ReconciliationResponse.Row(
                p.getId(),
                p.getStripeSessionId(),
                p.getStripePaymentIntentId(),
                p.getAmountCents(),
                p.getCurrency(),
                p.getStatus(),
                p.getPaymentType(),
                p.getEventRegistrationId(),
                eventName,
                teamName,
                playerName,
                userEmail,
                p.getCreatedAt(),
                p.getCompletedAt(),
                p.getRefundedAt(),
                discrepancyType
        );
    }

    private String resolveTeamName(Payment p, EventRegistration reg) {
        if (p.getTeam() != null && p.getTeam().getName() != null) return p.getTeam().getName();
        if (reg != null && reg.getTeam() != null) return reg.getTeam().getName();
        return null;
    }

    private String resolvePlayerName(Payment p) {
        if (p.getPlayer() == null) return null;
        String first = p.getPlayer().getFirstName();
        String last = p.getPlayer().getLastName();
        if (first == null && last == null) return null;
        return ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
    }

    private String detectDiscrepancy(Payment p) {
        boolean hasStripeRef = p.getStripeSessionId() != null || p.getStripePaymentIntentId() != null;
        if ("COMPLETED".equals(p.getStatus()) && !hasStripeRef) {
            return "UNPROCESSED_EVENT";
        }
        if (hasStripeRef
                && p.getEventRegistrationId() == null
                && p.getPaymentType() != null
                && REGISTRATION_PAYMENT_TYPES.contains(p.getPaymentType())) {
            return "ORPHANED_CHARGE";
        }
        return null;
    }

    private ReconciliationResponse.Summary summarize(List<ReconciliationResponse.Row> rows) {
        int total = rows.size();
        int withRef = 0;
        int withoutRef = 0;
        int discrepancyCount = 0;
        Map<String, Integer> byType = new HashMap<>();
        for (ReconciliationResponse.Row r : rows) {
            boolean hasRef = r.stripeSessionId() != null || r.stripePaymentIntentId() != null;
            if (hasRef) withRef++;
            else withoutRef++;
            if (r.discrepancyType() != null) {
                discrepancyCount++;
                byType.merge(r.discrepancyType(), 1, Integer::sum);
            }
        }
        return new ReconciliationResponse.Summary(total, withRef, withoutRef, discrepancyCount, byType);
    }

    private String csv(Object value) {
        if (value == null) return "";
        String s = value.toString();
        if (s.indexOf(',') < 0 && s.indexOf('"') < 0 && s.indexOf('\n') < 0) return s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
