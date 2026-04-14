package com.dtached.payment.checkout;

import com.dtached.model.Payment;
import com.dtached.model.Player;
import com.dtached.model.PricingTier;
import com.dtached.model.User;
import com.dtached.payment.port.EventGateway;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.UserRepository;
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

    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;
    private final PricingResolver pricingResolver;
    private final EventGateway eventGateway;
    private final StripeSessionGateway stripe;

    @Override
    public Class<CheckoutIntent.PlayerCardByCoach> intentType() {
        return CheckoutIntent.PlayerCardByCoach.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.PlayerCardByCoach intent) {
        User coach = userRepository.findByEmail(intent.actorEmail())
                .orElseThrow(() -> new RuntimeException("Coach not found"));

        Player player = playerRepository.findById(intent.playerId())
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (Boolean.TRUE.equals(player.getIsVerified())) {
            throw new IllegalStateException("Player is already verified");
        }
        if (player.getTeam() == null) {
            throw new IllegalStateException("Player is not on a team");
        }

        Long teamId = player.getTeam().getId();
        if (!eventGateway.isTeamAuthorized(coach.getId(), teamId)) {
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
                .userId(coach.getId())
                .playerId(player.getId())
                .teamId(teamId)
                .pricingTier(tier)
                .amountCents(tier.getPriceCents())
                .currency(tier.getCurrency())
                .status("PENDING")
                .paymentType("PLAYER_CARD")
                .description(description)
                .build();

        return new ResolvedCheckout(params, List.of(draft), tier.getPriceCents(), tier.getCurrency());
    }

    @Override
    public void settle(Payment payment, String stripeSessionId, Map<String, String> stripeMetadata) {
        if (payment.getPlayerId() == null) {
            log.warn("PlayerCardByCoach settle called on payment {} with no player id", payment.getId());
            return;
        }
        playerRepository.findById(payment.getPlayerId()).ifPresent(player -> {
            player.setIsVerified(true);
            player.setStatus("FREE_AGENT");
            playerRepository.save(player);
            log.info("Player {} verified via coach-paid Player Card", player.getId());
        });
    }
}
