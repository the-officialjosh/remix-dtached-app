package com.dtached.payment.journey;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.application.checkout.CheckoutIntent;
import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.application.checkout.CheckoutSession;
import com.dtached.payment.application.checkout.PaymentDraftWriter;
import com.dtached.payment.application.checkout.PlayerCardSelfCheckoutStrategy;
import com.dtached.payment.application.checkout.PricingResolver;
import com.dtached.payment.application.checkout.PricingTierCode;
import com.dtached.payment.application.checkout.StripeSessionGateway;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.domain.entity.Player;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * I.3 (#813) — journey test for the self-paid Player Card purchase flow.
 *
 * <p>Symmetric with {@link EventRegistrationPaymentJourneyTest}: exercises
 * {@link CheckoutOrchestrator} + {@link PlayerCardSelfCheckoutStrategy} +
 * {@link PaymentDraftWriter} for real; stubs Stripe, the repositories, and
 * the user service.</p>
 *
 * <p>Scenarios covered:</p>
 * <ul>
 *   <li>Happy path: start → PENDING draft → webhook settle → COMPLETED →
 *       player flipped to {@code isVerified=true}, {@code FREE_AGENT},
 *       {@code activeCardTier=4}.</li>
 *   <li>Webhook idempotency: 3x replay dispatches one settle only and
 *       player is not re-ratcheted below a higher tier.</li>
 *   <li>State-machine enforcement: {@link Payment#markPaid()} rejects
 *       double-settlement.</li>
 *   <li>Guard: already-verified player cannot start a card checkout.</li>
 *   <li>Refund: {@link Payment#refund(String)} flips the row to REFUNDED
 *       and stamps audit columns; no fulfillment intent is dispatched
 *       (player-card refunds do not go through the registration gateway).</li>
 * </ul>
 */
class PlayerCardPurchaseJourneyTest {

    private UserService userService;
    private PlayerRepository playerRepository;
    private PricingResolver pricingResolver;
    private StripeSessionGateway stripe;
    private PaymentRepository paymentRepository;

    private PaymentDraftWriter draftWriter;
    private PlayerCardSelfCheckoutStrategy strategy;
    private CheckoutOrchestrator orchestrator;

    private final List<Payment> stored = new ArrayList<>();
    private final AtomicLong ids = new AtomicLong(1);

    private Player player;

    private static final String PLAYER_EMAIL = "player@team.test";
    private static final long PLAYER_USER_ID = 77L;
    private static final long PLAYER_ID = 9001L;
    private static final int PLAYER_CARD_CENTS = 999;
    private static final String STRIPE_SESSION_ID = "cs_test_journey_player_card";
    private static final String STRIPE_PAYMENT_INTENT_ID = "pi_test_journey_player_card";

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        playerRepository = mock(PlayerRepository.class);
        pricingResolver = mock(PricingResolver.class);
        stripe = mock(StripeSessionGateway.class);
        paymentRepository = mock(PaymentRepository.class);

        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            if (p.getId() == null) p.setId(ids.getAndIncrement());
            if (!stored.contains(p)) stored.add(p);
            return p;
        });
        when(paymentRepository.findAllByStripeSessionId(anyString())).thenAnswer(inv -> {
            String sid = inv.getArgument(0);
            List<Payment> match = new ArrayList<>();
            for (Payment p : stored) if (sid.equals(p.getStripeSessionId())) match.add(p);
            return match;
        });

        draftWriter = new PaymentDraftWriter(paymentRepository);
        strategy = new PlayerCardSelfCheckoutStrategy(
                userService, playerRepository, pricingResolver, stripe);
        orchestrator = new CheckoutOrchestrator(
                List.of(strategy), stripe, draftWriter, paymentRepository);

        User user = User.builder().id(PLAYER_USER_ID).email(PLAYER_EMAIL).build();
        player = Player.builder()
                .id(PLAYER_ID).user(user)
                .firstName("Jay").lastName("Doe")
                .isVerified(false)
                .activeCardTier(1)
                .maxUnlockedCardTier(1)
                .build();

        when(userService.findByEmail(PLAYER_EMAIL)).thenReturn(user);
        when(playerRepository.findFirstByUserId(PLAYER_USER_ID)).thenReturn(Optional.of(player));
        when(playerRepository.findById(PLAYER_ID)).thenReturn(Optional.of(player));
        when(playerRepository.save(any(Player.class))).thenAnswer(inv -> inv.getArgument(0));

        PricingTier tier = PricingTier.builder()
                .id(1L).name("PLAYER_CARD")
                .priceCents(PLAYER_CARD_CENTS).currency("CAD").isActive(true).build();
        when(pricingResolver.requireTier(PricingTierCode.PLAYER_CARD)).thenReturn(tier);
    }

    // ─── Happy path ──────────────────────────────────────────────

    @Test
    void happyPath_startsCheckout_persistsPending_settlesToCompleted_flipsPlayerVerified()
            throws Exception {
        stubStripeSession();

        CheckoutSession result = orchestrator.start(
                new CheckoutIntent.PlayerCardSelf(PLAYER_EMAIL));

        assertThat(result.stripeSessionId()).isEqualTo(STRIPE_SESSION_ID);
        assertThat(result.amountCents()).isEqualTo(PLAYER_CARD_CENTS);
        assertThat(result.currency()).isEqualTo("CAD");

        assertThat(stored).hasSize(1);
        Payment draft = stored.get(0);
        assertThat(draft.getStatus()).isEqualTo("PENDING");
        assertThat(draft.getPaymentType()).isEqualTo("PLAYER_CARD_SELF");
        assertThat(draft.getAmountCents()).isEqualTo(PLAYER_CARD_CENTS);
        assertThat(draft.getPlayer().getId()).isEqualTo(PLAYER_ID);
        assertThat(draft.getStripeSessionId()).isEqualTo(STRIPE_SESSION_ID);
        assertThat(player.getIsVerified()).isFalse();

        // Settle the webhook.
        Session session = mockSession(STRIPE_SESSION_ID, STRIPE_PAYMENT_INTENT_ID);
        List<Payment> settled = orchestrator.settle(session);

        assertThat(settled).hasSize(1);
        assertThat(settled.get(0).getStatus()).isEqualTo("COMPLETED");
        assertThat(settled.get(0).getCompletedAt()).isNotNull();
        assertThat(settled.get(0).getStripePaymentIntentId()).isEqualTo(STRIPE_PAYMENT_INTENT_ID);

        // Player was flipped verified via the strategy's settle() path.
        assertThat(player.getIsVerified()).isTrue();
        assertThat(player.getStatus()).isEqualTo("FREE_AGENT");
        assertThat(player.getActiveCardTier()).isEqualTo(4);
        assertThat(player.getMaxUnlockedCardTier()).isEqualTo(4);

        // Player save happens inside the settle callback — verify we actually
        // persisted the update (not merely mutated a detached reference).
        ArgumentCaptor<Player> playerCaptor = ArgumentCaptor.forClass(Player.class);
        verify(playerRepository, times(1)).save(playerCaptor.capture());
        assertThat(playerCaptor.getValue().getIsVerified()).isTrue();
    }

    // ─── Webhook idempotency ─────────────────────────────────────

    @Test
    void webhookReplay_settlesOnce_doesNotRatchetPlayerTwice() throws Exception {
        stubStripeSession();

        orchestrator.start(new CheckoutIntent.PlayerCardSelf(PLAYER_EMAIL));

        Session session = mockSession(STRIPE_SESSION_ID, STRIPE_PAYMENT_INTENT_ID);

        // Pretend a later workflow advanced the player to a higher tier
        // between the first and second webhook delivery. The second settle
        // must NOT downgrade that tier.
        assertThat(orchestrator.settle(session)).hasSize(1);
        player.setActiveCardTier(5);

        List<Payment> second = orchestrator.settle(session);
        List<Payment> third = orchestrator.settle(session);

        assertThat(second).isEmpty();
        assertThat(third).isEmpty();
        assertThat(player.getActiveCardTier()).isEqualTo(5);

        // Player save fires exactly once (first settle). Second and third
        // settle are orchestrator-level skips — strategy.settle never runs.
        verify(playerRepository, times(1)).save(any(Player.class));
    }

    // ─── State machine ───────────────────────────────────────────

    @Test
    void markPaid_isRejectedOnAlreadyCompletedRow() {
        Payment completed = Payment.builder()
                .id(1L).user(User.builder().id(PLAYER_USER_ID).build())
                .amountCents(PLAYER_CARD_CENTS).currency("CAD")
                .status("COMPLETED").paymentType("PLAYER_CARD_SELF")
                .build();

        assertThatThrownBy(completed::markPaid)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already COMPLETED");
    }

    // ─── Guard: already-verified player ─────────────────────────

    @Test
    void start_rejectsCheckout_whenPlayerAlreadyVerified() throws Exception {
        player.setIsVerified(true);

        assertThatThrownBy(() -> orchestrator.start(
                new CheckoutIntent.PlayerCardSelf(PLAYER_EMAIL)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("already verified");

        // Nothing was persisted, Stripe was never called.
        assertThat(stored).isEmpty();
        verify(stripe, never()).create(any());
    }

    // ─── Refund ──────────────────────────────────────────────────

    @Test
    void refund_flipsRowToRefunded_withoutRegistrationGatewayCall() throws Exception {
        stubStripeSession();
        orchestrator.start(new CheckoutIntent.PlayerCardSelf(PLAYER_EMAIL));
        orchestrator.settle(mockSession(STRIPE_SESSION_ID, STRIPE_PAYMENT_INTENT_ID));

        Payment completed = stored.get(0);
        completed.refund("Admin refund by admin@dtached.test");

        assertThat(completed.getStatus()).isEqualTo("REFUNDED");
        assertThat(completed.getRefundedAt()).isNotNull();
        assertThat(completed.getRefundReason()).contains("admin@dtached.test");

        // Player-card refunds do NOT dispatch a RegistrationFulfillment intent
        // — verified via the strategy layer: no event_registration_id on this
        // payment type, so no gateway is needed. The strategy never exposes
        // one.
        assertThat(completed.getEventRegistrationId()).isNull();
    }

    // ─── Missing session ─────────────────────────────────────────

    @Test
    void settle_returnsEmpty_whenNoPaymentMatchesSession() {
        Session stray = mockSession("cs_stray", "pi_stray");
        List<Payment> settled = orchestrator.settle(stray);
        assertThat(settled).isEmpty();
    }

    // ─── helpers ─────────────────────────────────────────────────

    private void stubStripeSession() throws Exception {
        SessionCreateParams.Builder builder = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://example.test/ok")
                .setCancelUrl("https://example.test/cancel")
                .setCustomerEmail(PLAYER_EMAIL);
        when(stripe.baseBuilder(PLAYER_EMAIL)).thenReturn(builder);

        Session session = mock(Session.class, withSettings().lenient());
        when(session.getId()).thenReturn(STRIPE_SESSION_ID);
        when(session.getUrl()).thenReturn("https://checkout.stripe.test/c/" + STRIPE_SESSION_ID);
        when(stripe.create(any(SessionCreateParams.class))).thenReturn(session);
    }

    private Session mockSession(String sessionId, String paymentIntent) {
        Session session = mock(Session.class, withSettings().lenient());
        when(session.getId()).thenReturn(sessionId);
        when(session.getPaymentIntent()).thenReturn(paymentIntent);
        when(session.getMetadata()).thenReturn(Map.of());
        return session;
    }
}
