package com.dtached.payment.application.service;


import com.dtached.audit.application.service.AuditService;
import com.dtached.payment.application.service.PaymentService;
import com.dtached.payment.application.service.PaymentQueryService;
import com.dtached.payment.application.service.PaymentFulfillmentService;
import com.dtached.auth.domain.exception.UserNotFoundException;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.player.domain.entity.Player;
import com.dtached.payment.domain.entity.PricingTier;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.application.checkout.CheckoutOrchestrator;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.player.infrastructure.repository.PlayerRepository;
import com.dtached.payment.infrastructure.repository.PricingTierRepository;
import com.dtached.team.port.TeamQueryPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.dtached.auth.application.service.UserService;

/**
 * Post-RFC-C2 scope: PaymentService now covers only payment lifecycle
 * (Stripe-configured check + refunds). Checkout creation tests live alongside
 * each strategy in {@code com.dtached.payment.application.checkout}.
 *
 * <p>The class retains tests for {@link PaymentQueryService} and
 * {@link PaymentFulfillmentService} because they share the same
 * {@code @InjectMocks} graph — splitting them into separate files is pure
 * churn.</p>
 */
@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private PricingTierRepository pricingTierRepository; // used by PaymentQueryService
    @Mock
    private PlayerRepository playerRepository;
    @Mock
    private UserService userService;
    @Mock
    private TeamQueryPort teamQueryPort;
    @Mock
    private CheckoutOrchestrator orchestrator;
    @Mock
    private RegistrationFulfillmentGateway fulfillmentGateway;
    @Mock
    private AuditService auditService;
    @Mock
    private ApplicationEventPublisher events;

    @InjectMocks
    private PaymentService paymentService;
    @InjectMocks
    private PaymentQueryService paymentQueryService;
    @InjectMocks
    private PaymentFulfillmentService paymentFulfillmentService;

    // ─── isStripeConfigured ───

    @Test
    void isStripeConfigured_delegatesToOrchestrator() {
        when(orchestrator.isStripeConfigured()).thenReturn(false);
        assertFalse(paymentService.isStripeConfigured());
    }

    // ─── getAllPayments ───

    @Test
    void getAllPayments_shouldDelegateToRepo() {
        Payment p = Payment.builder().id(1L).status("COMPLETED").build();
        when(paymentRepository.findAll()).thenReturn(List.of(p));

        List<Payment> result = paymentQueryService.getAllPayments();

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).getId());
    }

    // ─── getUserPayments ───

    @Test
    void getUserPayments_shouldFindByUserId() {
        User user = User.builder().id(1L).email("test@test.com").build();
        when(userService.findByEmail("test@test.com")).thenReturn(user);
        when(paymentRepository.findByUserId(1L)).thenReturn(List.of(
                Payment.builder().id(10L).user(user).status("COMPLETED").build()
        ));

        List<Payment> result = paymentQueryService.getUserPayments("test@test.com");

        assertEquals(1, result.size());
        assertEquals(10L, result.get(0).getId());
    }

    @Test
    void getUserPayments_shouldThrowForUnknownUser() {
        when(userService.findByEmail("unknown@test.com"))
                .thenThrow(new UserNotFoundException("User not found: unknown@test.com"));
        assertThrows(UserNotFoundException.class, () -> paymentQueryService.getUserPayments("unknown@test.com"));
    }

    // ─── getPricingTiers ───

    @Test
    void getPricingTiers_shouldReturnAll() {
        PricingTier tier = PricingTier.builder().id(1L).name("PLAYER_CARD").priceCents(2500).build();
        when(pricingTierRepository.findAll()).thenReturn(List.of(tier));

        List<PricingTier> result = paymentQueryService.getPricingTiers();

        assertEquals(1, result.size());
        assertEquals("PLAYER_CARD", result.get(0).getName());
    }

    // ─── getRevenueSummary ───

    @Test
    void getRevenueSummary_shouldCalculateCorrectly() {
        Payment completed1 = Payment.builder().status("COMPLETED").paymentType("PLAYER_CARD_SELF").amountCents(2500).build();
        Payment completed2 = Payment.builder().status("COMPLETED").paymentType("TEAM_ENTRY").amountCents(5000).build();
        Payment pending = Payment.builder().status("PENDING").paymentType("PLAYER_CARD_SELF").amountCents(2500).build();
        when(paymentRepository.findAll()).thenReturn(List.of(completed1, completed2, pending));

        Map<String, Object> result = paymentQueryService.getRevenueSummary();

        assertEquals(7500L, result.get("totalRevenueCents"));
        assertEquals(2, result.get("totalPayments"));
        assertEquals(1L, result.get("playerCardCount"));
        assertEquals(1L, result.get("teamEntryCount"));
        assertEquals(1, result.get("pendingPayments"));
    }

    @Test
    void getRevenueSummary_shouldHandleEmptyPayments() {
        when(paymentRepository.findAll()).thenReturn(List.of());

        Map<String, Object> result = paymentQueryService.getRevenueSummary();

        assertEquals(0L, result.get("totalRevenueCents"));
        assertEquals(0, result.get("totalPayments"));
    }

    // ─── getTeamPaymentSummary ───

    @Test
    void getTeamPaymentSummary_shouldReturnCorrectSummary() {
        when(teamQueryPort.existsById(1L)).thenReturn(true);

        Player p1 = Player.builder().id(10L).isVerified(true).build();
        Player p2 = Player.builder().id(11L).isVerified(false).build();
        when(playerRepository.findByTeamId(1L)).thenReturn(List.of(p1, p2));

        Payment paid = Payment.builder().status("COMPLETED").amountCents(5000).build();
        Payment outstanding = Payment.builder().status("PENDING").amountCents(2500).build();
        when(paymentRepository.findByTeamId(1L)).thenReturn(List.of(paid, outstanding));

        Map<String, Object> result = paymentQueryService.getTeamPaymentSummary(1L);

        assertEquals(1L, result.get("teamId"));
        assertEquals(5000L, result.get("totalPaidCents"));
        assertEquals(2500L, result.get("totalOutstandingCents"));
        assertEquals(2, result.get("rosterCount"));
        assertEquals(1, result.get("verifiedRosterCount"));
        assertEquals(1, result.get("unverifiedRosterCount"));
    }

    @Test
    void getTeamPaymentSummary_shouldThrowForUnknownTeam() {
        when(teamQueryPort.existsById(99L)).thenReturn(false);
        assertThrows(RuntimeException.class, () -> paymentQueryService.getTeamPaymentSummary(99L));
    }

    // ─── refundPayment guard ───

    /**
     * Idempotency: calling refundPayment on a payment already in REFUNDED state
     * must return a result immediately — no Stripe call, no exception.
     */
    @Test
    void refundPayment_idempotent_whenAlreadyRefunded() throws Exception {
        Payment payment = Payment.builder()
                .id(99L)
                .status("REFUNDED")
                .stripePaymentIntentId("pi_already_done")
                .amountCents(4000)
                .build();
        when(orchestrator.isStripeConfigured()).thenReturn(true);
        when(paymentRepository.findById(99L)).thenReturn(Optional.of(payment));

        Map<String, String> result = paymentService.refundPayment(99L, "admin@test.com", null);

        assertEquals("Payment already refunded", result.get("message"));
        // No Stripe call, no save
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void refundPayment_shouldThrowWhenStripeNotConfigured() {
        when(orchestrator.isStripeConfigured()).thenReturn(false);
        assertThrows(IllegalStateException.class,
                () -> paymentService.refundPayment(1L, "admin@test.com", null));
    }

    // ─── refundPayment — Refunded intent propagation (#462) ───

    /**
     * #462: full refund on a registration-linked payment must dispatch
     * {@link RegistrationFulfillment.Refunded} exactly once so the
     * EventRegistration is updated immediately without relying solely on
     * the Stripe webhook.
     */
    @Test
    void refundPayment_propagatesRefundedIntent_forRegistrationPayment() throws Exception {
        Payment payment = Payment.builder()
                .id(1L)
                .status("COMPLETED")
                .stripePaymentIntentId("pi_test")
                .amountCents(5000)
                .eventRegistrationId(40L)
                .build();
        when(orchestrator.isStripeConfigured()).thenReturn(true);
        when(paymentRepository.findById(1L)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class))).thenReturn(payment);

        com.stripe.model.Refund mockRefund = new com.stripe.model.Refund();
        mockRefund.setId("re_test");

        try (MockedStatic<com.stripe.model.Refund> refundStatic = mockStatic(com.stripe.model.Refund.class)) {
            refundStatic.when(() -> com.stripe.model.Refund.create(any(com.stripe.param.RefundCreateParams.class)))
                    .thenReturn(mockRefund);

            paymentService.refundPayment(1L, "admin@test.com", null);
        }

        ArgumentCaptor<RegistrationFulfillment> captor = ArgumentCaptor.forClass(RegistrationFulfillment.class);
        verify(fulfillmentGateway, times(1)).apply(captor.capture());
        RegistrationFulfillment captured = captor.getValue();
        assertInstanceOf(RegistrationFulfillment.Refunded.class, captured);
        assertEquals(40L, captured.registrationId());
    }

    /**
     * #462: the admin-initiated refund path dispatches
     * {@link RegistrationFulfillment.Refunded} exactly once during
     * {@code refundPayment}. A subsequent webhook follow-up call to
     * {@code fulfillmentGateway.apply(Refunded)} must not throw — the gateway
     * adapter is idempotent (verified separately in {@code EventGatewayAdapterTest}
     * where it just sets {@code paymentStatus=REFUNDED} again on a duplicate).
     * This test covers the service-level "dispatch once, tolerate repeat" contract;
     * full adapter idempotency is proven against the real adapter, not this mock.
     */
    @Test
    void refundPayment_dispatchesRefundedIntentExactlyOnce_forFullRegistrationRefund() throws Exception {
        Payment payment = Payment.builder()
                .id(2L)
                .status("COMPLETED")
                .stripePaymentIntentId("pi_idem")
                .amountCents(3000)
                .eventRegistrationId(55L)
                .build();
        when(orchestrator.isStripeConfigured()).thenReturn(true);
        when(paymentRepository.findById(2L)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        com.stripe.model.Refund mockRefund = new com.stripe.model.Refund();
        mockRefund.setId("re_idem");

        try (MockedStatic<com.stripe.model.Refund> refundStatic = mockStatic(com.stripe.model.Refund.class)) {
            refundStatic.when(() -> com.stripe.model.Refund.create(any(com.stripe.param.RefundCreateParams.class)))
                    .thenReturn(mockRefund);

            // Admin-initiated refund — service dispatches Refunded intent
            paymentService.refundPayment(2L, "admin@test.com", null);
        }

        // Service dispatched Refunded intent exactly once during refundPayment
        verify(fulfillmentGateway, times(1)).apply(any(RegistrationFulfillment.Refunded.class));
        assertEquals("REFUNDED", payment.getStatus());

        // Webhook follow-up: a second direct gateway.apply(Refunded) must not throw
        // (adapter idempotency — it just sets paymentStatus=REFUNDED again).
        assertDoesNotThrow(() ->
                fulfillmentGateway.apply(new RegistrationFulfillment.Refunded(55L)));

        // Total apply calls: 1 (service) + 1 (webhook sim) = 2
        verify(fulfillmentGateway, times(2)).apply(any(RegistrationFulfillment.Refunded.class));
    }

    /**
     * #462: a partial refund (amountCents != null and less than full) must NOT
     * dispatch a Refunded intent — the guard at line 85 requires {@code !isPartial}.
     */
    @Test
    void refundPayment_skipsIntentForPartialRefund() throws Exception {
        Payment payment = Payment.builder()
                .id(3L)
                .status("COMPLETED")
                .stripePaymentIntentId("pi_partial")
                .amountCents(5000)
                .eventRegistrationId(60L)
                .build();
        when(orchestrator.isStripeConfigured()).thenReturn(true);
        when(paymentRepository.findById(3L)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        com.stripe.model.Refund mockRefund = new com.stripe.model.Refund();
        mockRefund.setId("re_partial");

        try (MockedStatic<com.stripe.model.Refund> refundStatic = mockStatic(com.stripe.model.Refund.class)) {
            refundStatic.when(() -> com.stripe.model.Refund.create(any(com.stripe.param.RefundCreateParams.class)))
                    .thenReturn(mockRefund);

            // Partial refund — 2500c of 5000c
            paymentService.refundPayment(3L, "admin@test.com", 2500L);
        }

        verify(fulfillmentGateway, never()).apply(any());
    }

    /**
     * #462: a package-upgrade payment ({@code eventRegistrationId == null}) must NOT
     * dispatch a Refunded intent — the guard at line 85 also requires a non-null
     * eventRegistrationId.
     */
    @Test
    void refundPayment_skipsIntentForPackageUpgrade_whenEventRegistrationIdNull() throws Exception {
        Payment payment = Payment.builder()
                .id(4L)
                .status("COMPLETED")
                .stripePaymentIntentId("pi_upgrade")
                .amountCents(2000)
                .eventRegistrationId(null) // package upgrade — no registration link
                .build();
        when(orchestrator.isStripeConfigured()).thenReturn(true);
        when(paymentRepository.findById(4L)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        com.stripe.model.Refund mockRefund = new com.stripe.model.Refund();
        mockRefund.setId("re_upgrade");

        try (MockedStatic<com.stripe.model.Refund> refundStatic = mockStatic(com.stripe.model.Refund.class)) {
            refundStatic.when(() -> com.stripe.model.Refund.create(any(com.stripe.param.RefundCreateParams.class)))
                    .thenReturn(mockRefund);

            paymentService.refundPayment(4L, "admin@test.com", null);
        }

        verify(fulfillmentGateway, never()).apply(any());
    }

    // Checkout-completion tests moved to PaymentFulfillmentServiceTest.
    // Per-row settlement tests moved to the individual strategy tests.
}
