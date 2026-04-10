package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private PricingTierRepository pricingTierRepository;
    @Mock private PlayerRepository playerRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeamRepository teamRepository;
    @Mock private TeamStaffRepository teamStaffRepository;
    @Mock private EventRegistrationRepository registrationRepository;
    @Mock private EventRegistrationPlayerRepository eventRegistrationPlayerRepository;
    @InjectMocks private PaymentService paymentService;

    // ─── isStripeConfigured ───

    @Test
    void isStripeConfigured_shouldReturnFalseForPlaceholder() {
        // stripeSecretKey is null by default in unit test context (no @Value injection)
        assertFalse(paymentService.isStripeConfigured());
    }

    // ─── getAllPayments ───

    @Test
    void getAllPayments_shouldDelegateToRepo() {
        Payment p = Payment.builder().id(1L).status("COMPLETED").build();
        when(paymentRepository.findAll()).thenReturn(List.of(p));

        List<Payment> result = paymentService.getAllPayments();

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

        List<Payment> result = paymentService.getUserPayments("test@test.com");

        assertEquals(1, result.size());
        assertEquals(10L, result.get(0).getId());
    }

    @Test
    void getUserPayments_shouldThrowForUnknownUser() {
        when(userRepository.findByEmail("unknown@test.com")).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> paymentService.getUserPayments("unknown@test.com"));
    }

    // ─── getPricingTiers ───

    @Test
    void getPricingTiers_shouldReturnAll() {
        PricingTier tier = PricingTier.builder().id(1L).name("PLAYER_CARD").priceCents(2500).build();
        when(pricingTierRepository.findAll()).thenReturn(List.of(tier));

        List<PricingTier> result = paymentService.getPricingTiers();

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

        Map<String, Object> result = paymentService.getRevenueSummary();

        assertEquals(7500L, result.get("totalRevenueCents"));
        assertEquals(2, result.get("totalPayments"));
        assertEquals(1L, result.get("playerCardCount"));
        assertEquals(1L, result.get("teamEntryCount"));
        assertEquals(1, result.get("pendingPayments"));
    }

    @Test
    void getRevenueSummary_shouldHandleEmptyPayments() {
        when(paymentRepository.findAll()).thenReturn(List.of());

        Map<String, Object> result = paymentService.getRevenueSummary();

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

        Map<String, Object> result = paymentService.getTeamPaymentSummary(1L);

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
        assertThrows(RuntimeException.class, () -> paymentService.getTeamPaymentSummary(99L));
    }

    // ─── createPlayerCardCheckout — guard tests (no Stripe call) ───

    @Test
    void createPlayerCardCheckout_shouldThrowWhenStripeNotConfigured() {
        assertThrows(IllegalStateException.class, () -> paymentService.createPlayerCardCheckout("test@test.com"));
    }

    @Test
    void createTeamEntryCheckout_shouldRejectUnmanagedTeam() {
        ReflectionTestUtils.setField(paymentService, "stripeSecretKey", "sk_test_configured");

        User coach = User.builder().id(7L).email("coach@test.com").role(UserRole.COACH).build();
        Team team = Team.builder().id(1L).name("Lions").build();
        TournamentEvent event = TournamentEvent.builder().id(4L).name("Spring Cup").entryFee(BigDecimal.valueOf(25)).build();
        EventRegistration registration = EventRegistration.builder()
                .id(5L)
                .team(team)
                .event(event)
                .purchasedSlots(2)
                .paidSlots(0)
                .build();

        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));
        when(teamStaffRepository.findByUserIdAndTeamId(7L, 1L)).thenReturn(Optional.empty());

        assertThrows(AccessDeniedException.class,
                () -> paymentService.createTeamEntryCheckout("coach@test.com", 1L, 5L, 1));
    }

    @Test
    void fulfillTeamEntry_shouldOnlyVerifyCoveredPlayers() {
        Team team = Team.builder().id(1L).name("Lions").build();
        EventRegistration registration = EventRegistration.builder()
                .id(9L)
                .team(team)
                .purchasedSlots(3)
                .paidSlots(0)
                .status("PENDING")
                .build();
        Player coveredPlayer = Player.builder().id(10L).isVerified(false).build();
        Player uncoveredPlayer = Player.builder().id(11L).isVerified(false).build();
        Payment payment = Payment.builder()
                .teamId(1L)
                .eventRegistrationId(9L)
                .paymentType("TEAM_ENTRY")
                .description("2 slot(s) — Spring Cup — Lions")
                .build();

        when(registrationRepository.findById(9L)).thenReturn(Optional.of(registration));
        when(eventRegistrationPlayerRepository.findByEventRegistrationId(9L)).thenReturn(List.of(
                EventRegistrationPlayer.builder()
                        .eventRegistration(registration)
                        .player(coveredPlayer)
                        .cardCoveragePurchased(true)
                        .build(),
                EventRegistrationPlayer.builder()
                        .eventRegistration(registration)
                        .player(uncoveredPlayer)
                        .cardCoveragePurchased(false)
                        .build()
        ));

        ReflectionTestUtils.invokeMethod(paymentService, "fulfillTeamEntry", payment);

        assertEquals(2, registration.getPaidSlots());
        assertTrue(Boolean.TRUE.equals(coveredPlayer.getIsVerified()));
        assertFalse(Boolean.TRUE.equals(uncoveredPlayer.getIsVerified()));
        verify(registrationRepository).save(registration);
        verify(playerRepository).save(coveredPlayer);
        verify(playerRepository, never()).save(uncoveredPlayer);
    }
}
