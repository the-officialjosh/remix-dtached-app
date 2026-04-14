package com.dtached.payment.checkout;

import com.dtached.model.Payment;
import com.dtached.model.Player;
import com.dtached.model.PricingTier;
import com.dtached.model.Team;
import com.dtached.model.User;
import com.dtached.payment.port.CheckoutContext;
import com.dtached.payment.port.EventGateway;
import com.dtached.payment.port.PackageSnapshot;
import com.dtached.payment.port.RegistrationPaymentStatus;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.UserRepository;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BulkCoachCheckoutStrategyTest {

    @Mock private UserRepository userRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private PricingResolver pricingResolver;
    @Mock private EventGateway eventGateway;
    @Mock private StripeSessionGateway stripe;

    @InjectMocks private BulkCoachCheckoutStrategy strategy;

    private final User coach = User.builder().id(7L).email("coach@test.com").build();
    private final Team team = Team.builder().id(1L).name("Lions").build();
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
    void intentTypeIsBulkCoach() {
        assertThat(strategy.intentType()).isEqualTo(CheckoutIntent.BulkCoach.class);
    }

    @Test
    void resolveWithOnlyPlayerCardsBuildsPendingDrafts() {
        Player p1 = Player.builder().id(11L).firstName("Alice").lastName("A")
                .isVerified(false).team(team).build();
        Player p2 = Player.builder().id(12L).firstName("Bob").lastName("B")
                .isVerified(false).team(team).build();

        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findById(11L)).thenReturn(Optional.of(p1));
        when(playerRepository.findById(12L)).thenReturn(Optional.of(p2));
        when(eventGateway.isTeamAuthorized(7L, 1L)).thenReturn(true);

        ResolvedCheckout resolved = strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L, 12L), List.of()));

        assertThat(resolved.amountCents()).isEqualTo(5000L); // 2 cards
        assertThat(resolved.drafts()).hasSize(2);
        assertThat(resolved.drafts()).allMatch(d -> "PLAYER_CARD".equals(d.getPaymentType()));
        assertThat(resolved.drafts()).allMatch(d -> "PENDING".equals(d.getStatus()));
    }

    @Test
    void resolveWithOnlyEventEntriesBuildsDrafts() {
        CheckoutContext ctx = new CheckoutContext(
                200L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.UNPAID,
                new PackageSnapshot(30L, "Team Entry", "TEAM", 10000L),
                true, "CAD");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(eventGateway.loadCheckoutContext(200L, 7L)).thenReturn(ctx);
        when(eventGateway.isTeamAuthorized(7L, 1L)).thenReturn(true);

        ResolvedCheckout resolved = strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(), List.of(200L)));

        assertThat(resolved.amountCents()).isEqualTo(10000L);
        assertThat(resolved.drafts()).hasSize(1);
        Payment draft = resolved.drafts().get(0);
        assertThat(draft.getPaymentType()).isEqualTo("TEAM_ENTRY");
        assertThat(draft.getEventRegistrationId()).isEqualTo(200L);
    }

    @Test
    void resolveRejectsBulkWithAllAlreadyPaid() {
        CheckoutContext paidCtx = new CheckoutContext(
                200L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.PAID,
                new PackageSnapshot(30L, "Team Entry", "TEAM", 10000L),
                true, "CAD");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(eventGateway.loadCheckoutContext(200L, 7L)).thenReturn(paidCtx);
        when(eventGateway.isTeamAuthorized(7L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(), List.of(200L))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No items to pay for");
    }

    @Test
    void resolveRejectsUnauthorizedTeamForPlayerCard() {
        Player p = Player.builder().id(11L).firstName("Alice").lastName("A")
                .isVerified(false).team(team).build();
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findById(11L)).thenReturn(Optional.of(p));
        when(eventGateway.isTeamAuthorized(7L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L), List.of())))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void resolveRejectsPlayerWithNoTeam() {
        Player p = Player.builder().id(11L).firstName("Alice").lastName("A")
                .isVerified(false).team(null).build();
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findById(11L)).thenReturn(Optional.of(p));

        assertThatThrownBy(() -> strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L), List.of())))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void resolveSkipsAlreadyVerifiedPlayerInBulk() {
        Player p1 = Player.builder().id(11L).firstName("Alice").lastName("A")
                .isVerified(true).team(team).build(); // already verified
        Player p2 = Player.builder().id(12L).firstName("Bob").lastName("B")
                .isVerified(false).team(team).build();
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findById(11L)).thenReturn(Optional.of(p1));
        when(playerRepository.findById(12L)).thenReturn(Optional.of(p2));
        when(eventGateway.isTeamAuthorized(7L, 1L)).thenReturn(true);

        ResolvedCheckout resolved = strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L, 12L), List.of()));

        assertThat(resolved.drafts()).hasSize(1);
        assertThat(resolved.drafts().get(0).getPlayerId()).isEqualTo(12L);
    }

    @Test
    void resolveRejectsEventEntryWithNoPackage() {
        CheckoutContext noPkg = new CheckoutContext(
                200L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.UNPAID,
                null, true, "CAD");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(eventGateway.loadCheckoutContext(200L, 7L)).thenReturn(noPkg);
        when(eventGateway.isTeamAuthorized(7L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(), List.of(200L))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void resolveMixesCardsAndEntries() {
        Player p1 = Player.builder().id(11L).firstName("Alice").lastName("A")
                .isVerified(false).team(team).build();
        CheckoutContext ctx = new CheckoutContext(
                200L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.UNPAID,
                new PackageSnapshot(30L, "Team Entry", "TEAM", 10000L),
                true, "CAD");
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findById(11L)).thenReturn(Optional.of(p1));
        when(eventGateway.loadCheckoutContext(200L, 7L)).thenReturn(ctx);
        when(eventGateway.isTeamAuthorized(7L, 1L)).thenReturn(true);

        ResolvedCheckout resolved = strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L), List.of(200L)));

        // 2500 card + 10000 entry
        assertThat(resolved.amountCents()).isEqualTo(12500L);
        assertThat(resolved.drafts()).hasSize(2);
    }
}
