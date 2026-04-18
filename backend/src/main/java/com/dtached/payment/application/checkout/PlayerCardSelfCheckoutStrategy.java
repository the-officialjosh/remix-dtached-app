package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.auth.application.service.UserService;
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

    private final UserService userService;
    private final PlayerRepository playerRepository;
    private final PricingResolver pricingResolver;
    private final StripeSessionGateway stripe;

    @Override
    public Class<CheckoutIntent.PlayerCardSelf> intentType() {
        return CheckoutIntent.PlayerCardSelf.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.PlayerCardSelf intent) {
        User user = userService.findByEmail(intent.actorEmail());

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
                .user(user)
                .player(player)
                .pricingTier(tier)
                .amountCents(tier.getPriceCents())
                .currency(tier.getCurrency())
                .status("PENDING")
                .paymentType("PLAYER_CARD_SELF")
                .description("Player Card — " + player.getFirstName() + " " + player.getLastName())
                .build();

        return new ResolvedCheckout(params, List.of(draft), tier.getPriceCents(), tier.getCurrency());
    }

    @Override
    public void settle(Payment payment, String stripeSessionId, Map<String, String> stripeMetadata) {
        if (payment.getPlayer() == null) {
            log.warn("PlayerCardSelf settle called on payment {} with no player", payment.getId());
            return;
        }
        playerRepository.findById(payment.getPlayer().getId()).ifPresent(player -> {
            player.setIsVerified(true);
            player.setStatus("FREE_AGENT");
            // Ratchet the unlock ceiling up to gold (4); never down.
            int currentMax = player.getMaxUnlockedCardTier() == null ? 1 : player.getMaxUnlockedCardTier();
            player.setMaxUnlockedCardTier(Math.max(4, currentMax));
            player.setActiveCardTier(4);
            playerRepository.save(player);
            log.info("Player {} verified via Player Card purchase (tier ratcheted to 4)", player.getId());
        });
    }
}
