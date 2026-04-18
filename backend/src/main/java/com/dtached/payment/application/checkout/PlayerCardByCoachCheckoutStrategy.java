package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.port.EventQueryPort;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.auth.application.service.UserService;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * {@link CheckoutStrategy} for {@link CheckoutIntent.PlayerCardByCoach} —
 * coach or team manager paying for a specific player's card on behalf of
 * their team.
 *
 * <p>Migrated from {@code PaymentService.createPlayerCardCheckoutByCoach}.
 * Requires: player has a team, coach is authorized for that team, player not
 * already verified. settle() marks the player verified.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PlayerCardByCoachCheckoutStrategy
        implements CheckoutStrategy<CheckoutIntent.PlayerCardByCoach> {

    private final UserService userService;
    private final PlayerRepository playerRepository;
    private final PricingResolver pricingResolver;
    private final EventQueryPort eventQueryPort;
    private final StripeSessionGateway stripe;

    @Override
    public Class<CheckoutIntent.PlayerCardByCoach> intentType() {
        return CheckoutIntent.PlayerCardByCoach.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.PlayerCardByCoach intent) {
        User coach = userService.findByEmail(intent.actorEmail());

        Player player = playerRepository.findById(intent.playerId())
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (Boolean.TRUE.equals(player.getIsVerified())) {
            throw new IllegalStateException("Player is already verified");
        }
        if (player.getTeam() == null) {
            throw new IllegalStateException("Player is not on a team");
        }

        com.dtached.team.domain.entity.Team team = player.getTeam();
        Long teamId = team.getId();
        if (!eventQueryPort.isTeamAuthorized(coach.getId(), teamId)) {
            throw new AccessDeniedException("You are not authorized to manage this team");
        }

        PricingTier tier = pricingResolver.requireTier(PricingTierCode.PLAYER_CARD);
        String description = "Player Card — " + player.getFirstName() + " "
                + player.getLastName() + " (Paid by team)";

        SessionCreateParams params = stripe.baseBuilder(intent.actorEmail())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(tier.getCurrency().toLowerCase())
                                .setUnitAmount((long) tier.getPriceCents())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Dtached Player Card — "
                                                + player.getFirstName() + " " + player.getLastName())
                                        .setDescription("Verified player status paid by team")
                                        .build())
                                .build())
                        .build())
                .putAllMetadata(IntentEnvelope.encode(intent, coach.getId()))
                .build();

        Payment draft = Payment.builder()
                .user(coach)
                .player(player)
                .team(team)
                .pricingTier(tier)
                .amountCents(tier.getPriceCents())
                .currency(tier.getCurrency())
                .status("PENDING")
                .paymentType("PLAYER_CARD_BY_COACH")
                .description(description)
                .build();

        return new ResolvedCheckout(params, List.of(draft), tier.getPriceCents(), tier.getCurrency());
    }

    @Override
    public void settle(Payment payment, String stripeSessionId, Map<String, String> stripeMetadata) {
        if (payment.getPlayer() == null) {
            log.warn("PlayerCardByCoach settle called on payment {} with no player", payment.getId());
            return;
        }
        playerRepository.findById(payment.getPlayer().getId()).ifPresent(player -> {
            player.setIsVerified(true);
            player.setStatus("FREE_AGENT");
            int currentMax = player.getMaxUnlockedCardTier() == null ? 1 : player.getMaxUnlockedCardTier();
            player.setMaxUnlockedCardTier(Math.max(4, currentMax));
            player.setActiveCardTier(4);
            playerRepository.save(player);
            log.info("Player {} verified via coach-paid Player Card (tier ratcheted to 4)", player.getId());
        });
    }
}
