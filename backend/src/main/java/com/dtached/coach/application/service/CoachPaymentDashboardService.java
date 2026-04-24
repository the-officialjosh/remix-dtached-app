package com.dtached.coach.application.service;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.auth.infrastructure.repository.UserRepository;
import com.dtached.payment.api.response.CoachPaymentDashboardResponse;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.domain.entity.TeamStaff;
import com.dtached.team.infrastructure.repository.TeamStaffRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read-model assembler for the coach payment dashboard endpoint
 * (issue #825). Lives in the coach module so it can compose
 * {@code TeamStaffRepository}, {@code PaymentRepository}, and
 * {@code EventRegistrationRepository} directly without crossing the
 * {@code payment.application.service..} / {@code registration.application..}
 * ACLs that bar service-layer cross-domain repository imports
 * (see {@code TeamAclTest}, {@code PaymentEventAclTest}).
 *
 * <p>Aggregates three payment sources into one payload:
 * <ul>
 *   <li>TEAM_ENTRY / PACKAGE_UPGRADE / UNIFORM_REQUEST payments on any
 *       team the caller holds staff membership on.</li>
 *   <li>PLAYER_CARD_BY_COACH payments the caller personally initiated
 *       (user_id matches the caller).</li>
 * </ul>
 * A payment touched via both paths is de-duplicated by id.
 */
@Service
@RequiredArgsConstructor
public class CoachPaymentDashboardService {

    private final UserRepository userRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final PaymentRepository paymentRepository;
    private final EventRegistrationRepository eventRegistrationRepository;

    @Transactional(readOnly = true)
    public CoachPaymentDashboardResponse buildForEmail(String email) {
        User caller = userRepository.findByEmail(email)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        List<TeamStaff> staffEntries = teamStaffRepository.findByUserId(caller.getId());
        List<Long> teamIds = staffEntries.stream()
                .map(s -> s.getTeam().getId())
                .toList();

        Set<Payment> collected = new LinkedHashSet<>();
        for (Long teamId : teamIds) {
            collected.addAll(paymentRepository.findByTeamId(teamId));
        }
        for (Payment p : paymentRepository.findByUserId(caller.getId())) {
            if ("PLAYER_CARD_BY_COACH".equals(p.getPaymentType())) {
                collected.add(p);
            }
        }

        Map<Long, String> eventNameByRegistrationId = resolveEventNames(collected);

        List<CoachPaymentDashboardResponse.Entry> entries = collected.stream()
                .sorted(Comparator.comparing(Payment::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(p -> toEntry(p, eventNameByRegistrationId))
                .toList();

        return new CoachPaymentDashboardResponse(entries, computeTotals(entries));
    }

    private Map<Long, String> resolveEventNames(Collection<Payment> payments) {
        List<Long> regIds = payments.stream()
                .map(Payment::getEventRegistrationId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (regIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> out = new HashMap<>();
        for (EventRegistration reg : eventRegistrationRepository.findAllByIdWithEventTeamPackage(regIds)) {
            if (reg.getEvent() != null && reg.getEvent().getName() != null) {
                out.put(reg.getId(), reg.getEvent().getName());
            }
        }
        return out;
    }

    private CoachPaymentDashboardResponse.Entry toEntry(
            Payment p,
            Map<Long, String> eventNameByRegistrationId) {
        Player player = p.getPlayer();
        Team team = p.getTeam();
        String eventName = p.getEventRegistrationId() != null
                ? eventNameByRegistrationId.get(p.getEventRegistrationId())
                : null;

        return new CoachPaymentDashboardResponse.Entry(
                p.getId(),
                p.getAmountCents(),
                p.getCurrency(),
                p.getStatus(),
                p.getPaymentType(),
                player != null ? player.getFullName() : null,
                team != null ? team.getName() : null,
                eventName,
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
        Set<String> refundedStatuses = new HashSet<>(List.of("REFUNDED", "PARTIALLY_REFUNDED"));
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

    @SuppressWarnings("unused")
    private static List<Long> copyOf(List<Long> list) {
        return new ArrayList<>(list);
    }
}
