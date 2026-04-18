package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.auth.application.service.UserService;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerCardSelfCheckoutStrategyTest {

    @Mock private UserService userService;
    @Mock private PlayerRepository playerRepository;
    @Mock private PricingResolver pricingResolver;
    @Mock private StripeSessionGateway stripe;

    @InjectMocks private PlayerCardSelfCheckoutStrategy strategy;

    private final User player = User.builder().id(1L).email("player@test.com").build();
    private final Player profile = Player.builder()
            .id(10L).firstName("Pat").lastName("Player").isVerified(false).build();
    private final PricingTier tier = PricingTier.builder()
            .id(1L).name("PLAYER_CARD").priceCents(2500).currency("CAD").build();

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(stripe.baseBuilder("player@test.com"))
                .thenReturn(SessionCreateParams.builder()
                        .setMode(SessionCreateParams.Mode.PAYMENT)
                        .setSuccessUrl("https://x/s")
                        .setCancelUrl("https://x/c")
                        .setCustomerEmail("player@test.com"));
    }

    @Test
    void intentTypeIsPlayerCardSelf() {
        assertThat(strategy.intentType()).isEqualTo(CheckoutIntent.PlayerCardSelf.class);
    }

    @Test
    void resolveBuildsHappyPath() {
        when(userService.findByEmail("player@test.com")).thenReturn(player);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(profile));
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);

        ResolvedCheckout resolved = strategy.resolve(
                new CheckoutIntent.PlayerCardSelf("player@test.com"));

        assertThat(resolved.amountCents()).isEqualTo(2500L);
        assertThat(resolved.drafts()).hasSize(1);
        Payment draft = resolved.drafts().get(0);
        assertThat(draft.getUser().getId()).isEqualTo(1L);
        assertThat(draft.getPlayer().getId()).isEqualTo(10L);
        assertThat(draft.getPricingTier()).isSameAs(tier);
        assertThat(draft.getPaymentType()).isEqualTo("PLAYER_CARD_SELF");
        assertThat(draft.getAmountCents()).isEqualTo(2500);
        assertThat(draft.getStatus()).isEqualTo("PENDING");
        assertThat(draft.getDescription()).contains("Pat Player");
    }

    @Test
    void resolveRejectsAlreadyVerifiedPlayer() {
        Player verified = Player.builder()
                .id(10L).firstName("Pat").lastName("Player").isVerified(true).build();
        when(userService.findByEmail("player@test.com")).thenReturn(player);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.of(verified));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.PlayerCardSelf("player@test.com")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already verified");
    }

    @Test
    void resolveRejectsMissingPlayerProfile() {
        when(userService.findByEmail("player@test.com")).thenReturn(player);
        when(playerRepository.findFirstByUserId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.PlayerCardSelf("player@test.com")))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("player profile");
    }

    @Test
    void settleMarksPlayerVerifiedAndSetsStatus() {
        Player linked = Player.builder().id(10L).firstName("Pat").lastName("Player").build();
        Payment payment = Payment.builder()
                .id(1L).player(linked).paymentType("PLAYER_CARD_SELF").build();
        Player toFulfill = Player.builder()
                .id(10L).isVerified(false).activeCardTier(1).maxUnlockedCardTier(1).build();
        when(playerRepository.findById(10L)).thenReturn(Optional.of(toFulfill));

        strategy.settle(payment, "cs_settle", Map.of());

        assertThat(toFulfill.getIsVerified()).isTrue();
        assertThat(toFulfill.getStatus()).isEqualTo("FREE_AGENT");
        assertThat(toFulfill.getMaxUnlockedCardTier()).isEqualTo(4);
        assertThat(toFulfill.getActiveCardTier()).isEqualTo(4);
        verify(playerRepository).save(toFulfill);
    }

    @Test
    void settleRatchetNeverLowersExistingMaxUnlockedTier() {
        Player linked = Player.builder().id(10L).firstName("Pat").lastName("Player").build();
        Payment payment = Payment.builder()
                .id(1L).player(linked).paymentType("PLAYER_CARD_SELF").build();
        // Hypothetical future state: max already past 4 — must not be lowered.
        Player toFulfill = Player.builder()
                .id(10L).isVerified(false).activeCardTier(1).maxUnlockedCardTier(5).build();
        when(playerRepository.findById(10L)).thenReturn(Optional.of(toFulfill));

        strategy.settle(payment, "cs_settle", Map.of());

        assertThat(toFulfill.getMaxUnlockedCardTier()).isEqualTo(5);
        assertThat(toFulfill.getActiveCardTier()).isEqualTo(4);
    }

    @Test
    void settleIsIdempotentForMissingPlayer() {
        Player linked = Player.builder().id(10L).firstName("Pat").lastName("Player").build();
        Payment payment = Payment.builder()
                .id(1L).player(linked).paymentType("PLAYER_CARD_SELF").build();
        when(playerRepository.findById(10L)).thenReturn(Optional.empty());

        // Should not throw
        strategy.settle(payment, "cs_settle", Map.of());
    }
}
