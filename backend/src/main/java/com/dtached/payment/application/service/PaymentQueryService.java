package com.dtached.payment.application.service;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.payment.infrastructure.repository.PricingTierRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.payment.infrastructure.repository.PricingTierRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.team.domain.entity.Team;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentQueryService {

    private final PaymentRepository paymentRepository;
    private final PricingTierRepository pricingTierRepository;
    private final PlayerRepository playerRepository;
    private final UserService userService;
    private final TeamRepository teamRepository;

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

        return Map.of(
                "totalRevenueCents", totalRevenue,
                "totalPayments", completed.size(),
                "playerCardCount", playerCardCount,
                "teamEntryCount", teamEntryCount,
                "pendingPayments", all.size() - completed.size()
        );
    }

    /**
     * Team-level payment summary.
     */
    public Map<String, Object> getTeamPaymentSummary(Long teamId) {
        teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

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
