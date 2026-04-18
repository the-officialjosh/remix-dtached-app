package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.port.CheckoutContext;
import com.dtached.event.port.EventQueryPort;
import com.dtached.event.port.PackageSnapshot;
import com.dtached.event.port.RegistrationPaymentStatus;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.auth.application.service.UserService;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BulkCoachCheckoutStrategyTest {

    @Mock private UserService userService;
    @Mock private PlayerRepository playerRepository;
    @Mock private PricingResolver pricingResolver;
    @Mock private EventQueryPort eventQueryPort;
    @Mock private StripeSessionGateway stripe;
    @Mock private TeamRepository teamRepository;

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

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findAllById(List.of(11L, 12L))).thenReturn(List.of(p1, p2));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);

        ResolvedCheckout resolved = strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L, 12L), List.of()));

        assertThat(resolved.amountCents()).isEqualTo(5000L); // 2 cards
        assertThat(resolved.drafts()).hasSize(2);
        assertThat(resolved.drafts()).allMatch(d -> "PLAYER_CARD_BY_COACH".equals(d.getPaymentType()));
        assertThat(resolved.drafts()).allMatch(d -> "PENDING".equals(d.getStatus()));
    }

    @Test
    void resolveWithOnlyEventEntriesBuildsDrafts() {
        CheckoutContext ctx = new CheckoutContext(
                200L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.UNPAID,
                new PackageSnapshot(30L, "Team Entry", "TEAM", 10000L),
                true, "CAD");
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContexts(List.of(200L), 7L)).thenReturn(List.of(ctx));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);
        when(teamRepository.findAllById(List.of(1L))).thenReturn(List.of(team));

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
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContexts(List.of(200L), 7L)).thenReturn(List.of(paidCtx));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(), List.of(200L))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("No items to pay for");
    }

    @Test
    void resolveRejectsUnauthorizedTeamForPlayerCard() {
        Player p = Player.builder().id(11L).firstName("Alice").lastName("A")
                .isVerified(false).team(team).build();
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findAllById(List.of(11L))).thenReturn(List.of(p));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L), List.of())))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void resolveRejectsPlayerWithNoTeam() {
        Player p = Player.builder().id(11L).firstName("Alice").lastName("A")
                .isVerified(false).team(null).build();
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findAllById(List.of(11L))).thenReturn(List.of(p));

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
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findAllById(List.of(11L, 12L))).thenReturn(List.of(p1, p2));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);

        ResolvedCheckout resolved = strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L, 12L), List.of()));

        assertThat(resolved.drafts()).hasSize(1);
        assertThat(resolved.drafts().get(0).getPlayer().getId()).isEqualTo(12L);
    }

    @Test
    void resolveRejectsEventEntryWithNoPackage() {
        CheckoutContext noPkg = new CheckoutContext(
                200L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.UNPAID,
                null, true, "CAD");
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContexts(List.of(200L), 7L)).thenReturn(List.of(noPkg));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);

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
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findAllById(List.of(11L))).thenReturn(List.of(p1));
        when(eventQueryPort.loadCheckoutContexts(List.of(200L), 7L)).thenReturn(List.of(ctx));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);
        when(teamRepository.findAllById(List.of(1L))).thenReturn(List.of(team));

        ResolvedCheckout resolved = strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(11L), List.of(200L)));

        // 2500 card + 10000 entry
        assertThat(resolved.amountCents()).isEqualTo(12500L);
        assertThat(resolved.drafts()).hasSize(2);
    }

    /**
     * Issue #379 — bulk checkout must call the batched port method ONCE per
     * invocation regardless of how many registrations are being paid for.
     * Regression guard: if someone reintroduces a per-id loop over
     * {@code eventQueryPort.loadCheckoutContext}, this assertion fails.
     */
    @Test
    void resolveBatchesEventEntriesIntoSingleGatewayCall() {
        java.util.List<Long> regIds = new java.util.ArrayList<>();
        java.util.List<CheckoutContext> contexts = new java.util.ArrayList<>();
        for (long i = 200L; i < 210L; i++) {
            regIds.add(i);
            contexts.add(new CheckoutContext(
                    i, 1L, "Lions", 4L, "Spring Cup",
                    RegistrationPaymentStatus.UNPAID,
                    new PackageSnapshot(30L, "Team Entry", "TEAM", 10000L),
                    true, "CAD"));
        }

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContexts(regIds, 7L)).thenReturn(contexts);
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);
        when(teamRepository.findAllById(List.of(1L))).thenReturn(List.of(team));

        ResolvedCheckout resolved = strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", List.of(), regIds));

        assertThat(resolved.drafts()).hasSize(10);
        // Exactly one batched gateway call — not ten per-id calls.
        verify(eventQueryPort, times(1)).loadCheckoutContexts(any(), anyLong());
        // And the single-item port is no longer used in bulk.
        verify(eventQueryPort, times(0)).loadCheckoutContext(anyLong(), anyLong());
    }

    /**
     * Issue #379 — same guard for the player-card branch.
     */
    @Test
    void resolveBatchesPlayerCardsIntoSingleRepositoryCall() {
        java.util.List<Long> playerIds = new java.util.ArrayList<>();
        java.util.List<Player> players = new java.util.ArrayList<>();
        for (long i = 11L; i < 21L; i++) {
            playerIds.add(i);
            players.add(Player.builder().id(i).firstName("P" + i).lastName("X")
                    .isVerified(false).team(team).build());
        }

        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
        when(playerRepository.findAllById(playerIds)).thenReturn(players);
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);

        ResolvedCheckout resolved = strategy.resolve(new CheckoutIntent.BulkCoach(
                "coach@test.com", playerIds, List.of()));

        assertThat(resolved.drafts()).hasSize(10);
        // Exactly one batched findAllById — not ten findById calls.
        verify(playerRepository, times(1)).findAllById(playerIds);
        verify(playerRepository, times(0)).findById(anyLong());
    }
}
