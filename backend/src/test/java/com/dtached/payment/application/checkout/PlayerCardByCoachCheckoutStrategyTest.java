package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.port.EventQueryPort;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.auth.application.service.UserService;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlayerCardByCoachCheckoutStrategyTest {

    @Mock private UserService userService;
    @Mock private PlayerRepository playerRepository;
    @Mock private PricingResolver pricingResolver;
    @Mock private EventQueryPort eventQueryPort;
    @Mock private StripeSessionGateway stripe;

    @InjectMocks private PlayerCardByCoachCheckoutStrategy strategy;

    private final User coach = User.builder().id(7L).email("coach@test.com").build();
    private final Team team = Team.builder().id(1L).name("Lions").build();
    private final Player player = Player.builder()
            .id(42L).firstName("Pat").lastName("Player")
            .isVerified(false).team(team).build();
    private final PricingTier tier = PricingTier.builder()
            .id(1L).name("PLAYER_CARD").priceCents(2500).currency("CAD").build();

    @BeforeEach
    void setUp() {
        org.mockito.Mockito.lenient().when(stripe.baseBuilder("coach@test.com"))
                .thenReturn(SessionCreateParams.builder()
                        .setMode(SessionCreateParams.Mode.PAYMENT)
                        .setSuccessUrl("https://x/s")
                        .setCancelUrl("https://x/c")
                        .setCustomerEmail("coach@test.com"));
    }

    @Test
    void intentTypeIsPlayerCardByCoach() {
        assertThat(strategy.intentType()).isEqualTo(CheckoutIntent.PlayerCardByCoach.class);
    }

    @Test
    void resolveBuildsHappyPath() {
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(playerRepository.findById(42L)).thenReturn(Optional.of(player));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);

        ResolvedCheckout resolved = strategy.resolve(
                new CheckoutIntent.PlayerCardByCoach("coach@test.com", 42L));

        assertThat(resolved.amountCents()).isEqualTo(2500L);
        Payment draft = resolved.drafts().get(0);
        assertThat(draft.getUser().getId()).isEqualTo(7L);
        assertThat(draft.getPlayer().getId()).isEqualTo(42L);
        assertThat(draft.getTeam().getId()).isEqualTo(1L);
        assertThat(draft.getPaymentType()).isEqualTo("PLAYER_CARD_BY_COACH");
        assertThat(draft.getDescription()).contains("Paid by team");
    }

    @Test
    void resolveRejectsAlreadyVerified() {
        Player verified = Player.builder()
                .id(42L).isVerified(true).team(team).build();
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(playerRepository.findById(42L)).thenReturn(Optional.of(verified));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.PlayerCardByCoach("coach@test.com", 42L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void resolveRejectsPlayerWithNoTeam() {
        Player noTeam = Player.builder()
                .id(42L).isVerified(false).team(null).build();
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(playerRepository.findById(42L)).thenReturn(Optional.of(noTeam));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.PlayerCardByCoach("coach@test.com", 42L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void resolveRejectsUnauthorizedCoach() {
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(playerRepository.findById(42L)).thenReturn(Optional.of(player));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.PlayerCardByCoach("coach@test.com", 42L)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void settleMarksPlayerVerified() {
        Player linked = Player.builder().id(42L).firstName("Pat").lastName("Player").build();
        Payment payment = Payment.builder()
                .id(1L).player(linked).paymentType("PLAYER_CARD_BY_COACH").build();
        Player toFulfill = Player.builder().id(42L).isVerified(false).build();
        when(playerRepository.findById(42L)).thenReturn(Optional.of(toFulfill));

        strategy.settle(payment, "cs_settle", Map.of());

        assertThat(toFulfill.getIsVerified()).isTrue();
        assertThat(toFulfill.getStatus()).isEqualTo("FREE_AGENT");
        verify(playerRepository).save(toFulfill);
    }
}
