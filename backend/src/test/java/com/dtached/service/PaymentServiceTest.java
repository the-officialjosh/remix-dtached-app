package com.dtached.service;

import com.dtached.model.Payment;
import com.dtached.model.Player;
import com.dtached.model.PricingTier;
import com.dtached.model.Team;
import com.dtached.model.User;
import com.dtached.payment.checkout.CheckoutOrchestrator;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.repository.PaymentRepository;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.PricingTierRepository;
import com.dtached.repository.TeamRepository;
import com.dtached.repository.UserRepository;
import com.stripe.model.checkout.Session;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Post-RFC-C2 scope: PaymentService now covers only payment lifecycle
 * (Stripe-configured check + refunds). Checkout creation tests live alongside
 * each strategy in {@code com.dtached.payment.checkout}.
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
    private UserRepository userRepository;
    @Mock
    private TeamRepository teamRepository;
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
        when(userRepository.findByEmail("test@test.com")).thenReturn(Optional.of(user));
        when(paymentRepository.findByUserId(1L)).thenReturn(List.of(
                Payment.builder().id(10L).userId(1L).status("COMPLETED").build()
        ));

        List<Payment> result = paymentQueryService.getUserPayments("test@test.com");

        assertEquals(1, result.size());
        assertEquals(10L, result.get(0).getId());
    }

    @Test
    void getUserPayments_shouldThrowForUnknownUser() {
        when(userRepository.findByEmail("unknown@test.com")).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> paymentQueryService.getUserPayments("unknown@test.com"));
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
        Payment completed1 = Payment.builder().status("COMPLETED").paymentType("PLAYER_CARD").amountCents(2500).build();
        Payment completed2 = Payment.builder().status("COMPLETED").paymentType("TEAM_ENTRY").amountCents(5000).build();
        Payment pending = Payment.builder().status("PENDING").paymentType("PLAYER_CARD").amountCents(2500).build();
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
        Team team = Team.builder().id(1L).name("Lions").build();
        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));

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
        when(teamRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> paymentQueryService.getTeamPaymentSummary(99L));
    }

    // ─── refundPayment guard ───

    @Test
    void refundPayment_shouldThrowWhenStripeNotConfigured() {
        when(orchestrator.isStripeConfigured()).thenReturn(false);
        assertThrows(IllegalStateException.class,
                () -> paymentService.refundPayment(1L, "admin@test.com", null));
    }

    // ─── fulfillTeamEntry — dispatches TeamEntryPaid intent (FulfillmentService) ───

    @Test
    void fulfillTeamEntry_shouldDispatchTeamEntryPaidIntent() {
        Payment payment = Payment.builder()
                .teamId(1L)
                .eventRegistrationId(9L)
                .paymentType("TEAM_ENTRY")
                .description("2 slot(s) — Spring Cup — Lions")
                .build();

        ReflectionTestUtils.invokeMethod(paymentFulfillmentService, "fulfillTeamEntry", payment);

        ArgumentCaptor<RegistrationFulfillment> captor =
                ArgumentCaptor.forClass(RegistrationFulfillment.class);
        verify(fulfillmentGateway).apply(captor.capture());
        RegistrationFulfillment captured = captor.getValue();
        assertEquals(9L, captured.registrationId());
        assertEquals(RegistrationFulfillment.TeamEntryPaid.class, captured.getClass());
        assertEquals(2, ((RegistrationFulfillment.TeamEntryPaid) captured).slotsPaid());
    }

    @Test
    void fulfillTeamEntry_shouldSkipWhenNoRegistrationId() {
        Payment payment = Payment.builder()
                .teamId(1L)
                .paymentType("TEAM_ENTRY")
                .build();

        ReflectionTestUtils.invokeMethod(paymentFulfillmentService, "fulfillTeamEntry", payment);

        verify(fulfillmentGateway, never()).apply(any());
    }

    // ─── handleCheckoutComplete — idempotency (FulfillmentService) ───

    @Test
    void handleCheckoutComplete_shouldSkipAlreadyCompletedPayments() {
        Payment alreadyCompleted = Payment.builder()
                .id(1L)
                .status("COMPLETED")
                .paymentType("PLAYER_CARD")
                .playerId(10L)
                .amountCents(2500)
                .currency("CAD")
                .completedAt(LocalDateTime.now().minusMinutes(5))
                .stripePaymentIntentId("pi_existing")
                .build();

        Payment pendingPayment = Payment.builder()
                .id(2L)
                .status("PENDING")
                .paymentType("PLAYER_CARD")
                .playerId(11L)
                .amountCents(2500)
                .currency("CAD")
                .build();

        when(paymentRepository.findAllByStripeSessionId("cs_test_123"))
                .thenReturn(List.of(alreadyCompleted, pendingPayment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        Player player = Player.builder().id(11L).isVerified(false).build();
        when(playerRepository.findById(11L)).thenReturn(Optional.of(player));

        Session session = mock(Session.class);
        when(session.getId()).thenReturn("cs_test_123");
        when(session.getPaymentIntent()).thenReturn("pi_new");

        ReflectionTestUtils.invokeMethod(paymentFulfillmentService, "handleCheckoutComplete", session);

        verify(paymentRepository, never()).save(alreadyCompleted);
        assertEquals("COMPLETED", alreadyCompleted.getStatus());
        assertEquals("pi_existing", alreadyCompleted.getStripePaymentIntentId());

        verify(paymentRepository).save(pendingPayment);
        assertEquals("COMPLETED", pendingPayment.getStatus());
        assertEquals("pi_new", pendingPayment.getStripePaymentIntentId());
    }
}
