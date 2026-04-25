package com.dtached.coach.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.payment.api.response.CoachPaymentDashboardResponse;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Read-model service for the event-scoped coach payment view (issue #825,
 * {@code GET /api/events/{eventId}/payments}).
 *
 * <p>Complements {@link CoachPaymentDashboardService} (which aggregates across
 * all managed teams) with a per-event slice. Scoping rules:
 * <ul>
 *   <li>ADMIN callers bypass the membership check — they can view any event.</li>
 *   <li>COACH callers must have a {@code TeamStaff} record on at least one team
 *       registered for the event — otherwise a 403 is raised.</li>
 * </ul>
 *
 * <p>Lives in the coach module so it can safely import
 * {@code TeamStaffRepository} and {@code EventRegistrationRepository} alongside
 * {@code PaymentRepository} without violating the Payment-Event ACL enforced by
 * {@code PaymentEventAclTest}.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CoachPaymentQueryService {

    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final PaymentRepository paymentRepository;

    /**
     * Returns all payments for registrations belonging to the given event,
     * scoped to teams the caller manages.
     *
     * <p>Admin callers receive the full event picture (all teams). Coach
     * callers receive only rows whose {@code team_id} belongs to a team on
     * which they hold staff membership. If a coach has no membership on any
     * team registered for the event an {@link AccessDeniedException} is
     * thrown, which the security layer maps to HTTP 403.</p>
     *
     * @param eventId   the tournament event id
     * @param userEmail the authenticated user's email (from {@code Authentication.getName()})
     * @param isAdmin   whether the caller holds global ADMIN role
     * @return assembled dashboard response scoped to the event
     */
    @Transactional(readOnly = true)
    public CoachPaymentDashboardResponse listForEvent(Long eventId, String userEmail, boolean isAdmin) {
        User caller = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new UserNotFoundException("User not found: " + userEmail));

        List<Payment> eventPayments = paymentRepository.findByEventIdViaRegistrations(eventId);

        if (!isAdmin) {
            // Filter to payments on teams the caller manages
            Set<Long> managedTeamIds = getManagedTeamIds(caller.getId());
            if (managedTeamIds.isEmpty()) {
                throw new AccessDeniedException(
                        "Coach has no team memberships for event " + eventId);
            }
            eventPayments = eventPayments.stream()
                    .filter(p -> p.getTeam() != null && managedTeamIds.contains(p.getTeam().getId()))
                    .toList();
            if (eventPayments.isEmpty()) {
                // The coach is authenticated but has no team registered for this event
                throw new AccessDeniedException(
                        "Coach does not manage a team registered for event " + eventId);
            }
        }

        List<CoachPaymentDashboardResponse.Entry> entries = eventPayments.stream()
                .sorted(Comparator.comparing(Payment::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toEntry)
                .toList();

        return new CoachPaymentDashboardResponse(entries, computeTotals(entries));
    }

    private Set<Long> getManagedTeamIds(Long userId) {
        return new HashSet<>(
                teamStaffRepository.findByUserId(userId).stream()
                        .map(s -> s.getTeam().getId())
                        .toList());
    }

    private CoachPaymentDashboardResponse.Entry toEntry(Payment p) {
        Player player = p.getPlayer();
        Team team = p.getTeam();
        return new CoachPaymentDashboardResponse.Entry(
                p.getId(),
                p.getAmountCents(),
                p.getCurrency(),
                p.getStatus(),
                p.getPaymentType(),
                player != null ? player.getFullName() : null,
                team != null ? team.getName() : null,
                null, // eventName derived from the event itself — caller knows eventId
                p.getDescription(),
                p.getCreatedAt(),
                p.getCompletedAt(),
                p.getRefundedAt(),
                p.getRefundReason());
    }

    private CoachPaymentDashboardResponse.Totals computeTotals(
            List<CoachPaymentDashboardResponse.Entry> entries) {
        long total = entries.size();
        long revenue = 0;
        long pending = 0;
        long completed = 0;
        long refunded = 0;
        Set<String> refundedStatuses = Set.of("REFUNDED", "PARTIALLY_REFUNDED");
        for (CoachPaymentDashboardResponse.Entry e : entries) {
            String status = e.status() == null ? "" : e.status();
            if ("COMPLETED".equals(status)) {
                completed += 1;
                revenue += e.amountCents() == null ? 0 : e.amountCents();
            } else if ("PENDING".equals(status)) {
                pending += 1;
            } else if (refundedStatuses.contains(status)) {
                refunded += 1;
            }
        }
        return new CoachPaymentDashboardResponse.Totals(total, revenue, pending, completed, refunded);
    }
}
