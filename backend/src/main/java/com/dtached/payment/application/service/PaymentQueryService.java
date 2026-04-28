package com.dtached.payment.application.service;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.payment.infrastructure.repository.PricingTierRepository;
import com.dtached.team.port.TeamQueryPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.dtached.auth.application.service.UserService;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentQueryService {

    private final PaymentRepository paymentRepository;
    private final PricingTierRepository pricingTierRepository;
    private final PlayerRepository playerRepository;
    private final UserService userService;
    private final TeamQueryPort teamQueryPort;

    /**
     * Get all payments (admin).
     */
    public List<Payment> getAllPayments() {
        return paymentRepository.findAll();
    }

    /**
     * Get payments for a specific user.
     */
    public List<Payment> getUserPayments(String email) {
        User user = userService.findByEmail(email);
        return paymentRepository.findByUserId(user.getId());
    }

    /**
     * Get pricing tiers.
     */
    @org.springframework.cache.annotation.Cacheable("paymentTiers")
    public List<PricingTier> getPricingTiers() {
        return pricingTierRepository.findAll();
    }

    /**
     * Revenue summary for admin dashboard.
     *
     * <p>Surfaces both COMPLETED and PENDING totals separately so a stuck
     * webhook situation (Payments collected by Stripe but never settled
     * because of a webhook delivery failure) becomes visible at a glance —
     * see #943.
     */
    public Map<String, Object> getRevenueSummary() {
        List<Payment> all = paymentRepository.findAll();
        List<Payment> completed = all.stream()
                .filter(p -> "COMPLETED".equals(p.getStatus()))
                .toList();

        long totalRevenue = completed.stream()
                .mapToLong(Payment::getAmountCents).sum();
        long playerCardCount = completed.stream()
                .filter(p -> "PLAYER_CARD_SELF".equals(p.getPaymentType())
                        || "PLAYER_CARD_BY_COACH".equals(p.getPaymentType())).count();
        long teamEntryCount = completed.stream()
                .filter(p -> "TEAM_ENTRY".equals(p.getPaymentType())).count();

        // Stripe-initiated PENDING rows (have a stripeSessionId) — money the
        // platform should have received but the webhook hasn't settled yet.
        long pendingRevenueCents = all.stream()
                .filter(p -> "PENDING".equals(p.getStatus()))
                .filter(p -> p.getStripeSessionId() != null && !p.getStripeSessionId().isBlank())
                .mapToLong(Payment::getAmountCents).sum();

        LocalDateTime lastPaidAt = completed.stream()
                .map(Payment::getCompletedAt)
                .filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);

        // Use HashMap so we can put a nullable lastPaidAt — Map.of() rejects nulls.
        Map<String, Object> result = new HashMap<>();
        result.put("totalRevenueCents", totalRevenue);
        result.put("totalPayments", completed.size());
        result.put("playerCardCount", playerCardCount);
        result.put("teamEntryCount", teamEntryCount);
        result.put("pendingPayments", all.size() - completed.size());
        result.put("pendingRevenueCents", pendingRevenueCents);
        result.put("lastPaidAt", lastPaidAt);
        return result;
    }

    /**
     * Team-level payment summary.
     */
    public Map<String, Object> getTeamPaymentSummary(Long teamId) {
        if (!teamQueryPort.existsById(teamId)) {
            throw new RuntimeException("Team not found");
        }

        List<Player> teamPlayers = playerRepository.findByTeamId(teamId);

        List<Payment> teamPayments = paymentRepository.findByTeamId(teamId);

        long totalPaid = teamPayments.stream()
                .filter(p -> "COMPLETED".equals(p.getStatus()))
                .mapToLong(Payment::getAmountCents).sum();

        long totalOutstanding = teamPayments.stream()
                .filter(p -> "PENDING".equals(p.getStatus()))
                .mapToLong(Payment::getAmountCents).sum();

        List<Long> verifiedPlayerIds = teamPlayers.stream()
                .filter(player -> Boolean.TRUE.equals(player.getIsVerified()))
                .map(Player::getId)
                .toList();

        return Map.of(
                "teamId", teamId,
                "totalPaidCents", totalPaid,
                "totalOutstandingCents", totalOutstanding,
                "verifiedPlayerIds", verifiedPlayerIds,
                "rosterCount", teamPlayers.size(),
                "verifiedRosterCount", verifiedPlayerIds.size(),
                "unverifiedRosterCount", teamPlayers.size() - verifiedPlayerIds.size(),
                "payments", teamPayments
        );
    }
}
