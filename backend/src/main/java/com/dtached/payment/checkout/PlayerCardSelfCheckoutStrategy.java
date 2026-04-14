package com.dtached.payment.checkout;

import com.dtached.model.Payment;
import com.dtached.model.Player;
import com.dtached.model.PricingTier;
import com.dtached.model.User;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.UserRepository;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * {@link CheckoutStrategy} for {@link CheckoutIntent.PlayerCardSelf} —
 * player paying for their own Player Card.
 *
 * <p>Migrated 1:1 from {@code PaymentService.createPlayerCardCheckout}.
 * settle() verifies the player and moves them to {@code FREE_AGENT}.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PlayerCardSelfCheckoutStrategy
        implements CheckoutStrategy<CheckoutIntent.PlayerCardSelf> {

    private final UserRepository userRepository;
    private final PlayerRepository playerRepository;
    private final PricingResolver pricingResolver;
    private final StripeSessionGateway stripe;

    @Override
    public Class<CheckoutIntent.PlayerCardSelf> intentType() {
        return CheckoutIntent.PlayerCardSelf.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.PlayerCardSelf intent) {
        User user = userRepository.findByEmail(intent.actorEmail())
                .orElseThrow(() -> new RuntimeException("User not found"));

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));

        if (Boolean.TRUE.equals(player.getIsVerified())) {
            throw new IllegalStateException("Player is already verified");
        }

        PricingTier tier = pricingResolver.requireTier(PricingTierCode.PLAYER_CARD);

        SessionCreateParams params = stripe.baseBuilder(intent.actorEmail())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(tier.getCurrency().toLowerCase())
                                .setUnitAmount((long) tier.getPriceCents())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Dtached Player Card")
                                        .setDescription("Verified player status + digital player card")
                                        .build())
                                .build())
                        .build())
                .putAllMetadata(IntentEnvelope.encode(intent, user.getId()))
                .putMetadata("player_id", player.getId().toString())
                .build();

        Payment draft = Payment.builder()
                .userId(user.getId())
                .playerId(player.getId())
                .pricingTier(tier)
                .amountCents(tier.getPriceCents())
                .currency(tier.getCurrency())
                .status("PENDING")
                .paymentType("PLAYER_CARD")
                .description("Player Card — " + player.getFirstName() + " " + player.getLastName())
                .build();

        return new ResolvedCheckout(params, List.of(draft), tier.getPriceCents(), tier.getCurrency());
    }

    @Override
    public void settle(Payment payment, String stripeSessionId, Map<String, String> stripeMetadata) {
        if (payment.getPlayerId() == null) {
            log.warn("PlayerCardSelf settle called on payment {} with no player id", payment.getId());
            return;
        }
        playerRepository.findById(payment.getPlayerId()).ifPresent(player -> {
            player.setIsVerified(true);
            player.setStatus("FREE_AGENT");
            playerRepository.save(player);
            log.info("Player {} verified via Player Card purchase", player.getId());
        });
    }
}
