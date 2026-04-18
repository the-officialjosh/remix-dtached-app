package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.port.CheckoutContext;
import com.dtached.event.port.EventQueryPort;
import com.dtached.event.port.PackageSnapshot;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.event.port.RegistrationPaymentStatus;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.auth.application.service.UserService;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamEntryCheckoutStrategyTest {

    @Mock private UserService userService;
    @Mock private EventQueryPort eventQueryPort;
    @Mock private RegistrationFulfillmentGateway fulfillmentGateway;
    @Mock private StripeSessionGateway stripe;
    @Mock private TeamRepository teamRepository;

    @InjectMocks private TeamEntryCheckoutStrategy strategy;

    private final User coach = User.builder().id(7L).email("coach@test.com").build();
    private final Team team = Team.builder().id(1L).name("Lions").build();
    private final CheckoutContext happyCtx = new CheckoutContext(
            100L, 1L, "Lions", 4L, "Spring Cup",
            RegistrationPaymentStatus.UNPAID,
            new PackageSnapshot(30L, "Team Entry", "TEAM", 10000L),
            true, "CAD");

    @BeforeEach
    void stubStripeBuilder() {
        // The builder is the primary collaborator; return a real Stripe builder
        // so strategies can chain .addLineItem / .putMetadata. Lenient because
        // most guard tests short-circuit before reaching the builder.
        org.mockito.Mockito.lenient().when(stripe.baseBuilder("coach@test.com"))
                .thenReturn(SessionCreateParams.builder()
                        .setMode(SessionCreateParams.Mode.PAYMENT)
                        .setSuccessUrl("https://x/s")
                        .setCancelUrl("https://x/c")
                        .setCustomerEmail("coach@test.com"));
    }

    @Test
    void intentTypeIsTeamEntry() {
        assertThat(strategy.intentType()).isEqualTo(CheckoutIntent.TeamEntry.class);
    }

    @Test
    void resolveBuildsParamsAndDraftForHappyPath() {
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(happyCtx);
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);
        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));

        ResolvedCheckout resolved = strategy.resolve(
                new CheckoutIntent.TeamEntry("coach@test.com", 1L, 100L));

        assertThat(resolved.amountCents()).isEqualTo(10000L);
        assertThat(resolved.currency()).isEqualTo("CAD");
        assertThat(resolved.drafts()).hasSize(1);

        Payment draft = resolved.drafts().get(0);
        assertThat(draft.getUser().getId()).isEqualTo(7L);
        assertThat(draft.getTeam().getId()).isEqualTo(1L);
        assertThat(draft.getEventRegistrationId()).isEqualTo(100L);
        assertThat(draft.getPaymentType()).isEqualTo("TEAM_ENTRY");
        assertThat(draft.getAmountCents()).isEqualTo(10000);
        assertThat(draft.getCurrency()).isEqualTo("CAD");
        assertThat(draft.getStatus()).isEqualTo("PENDING");
    }

    @Test
    void resolveRejectsMismatchedTeamId() {
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(happyCtx);

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.TeamEntry("coach@test.com", 999L, 100L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("does not belong to this team");
    }

    @Test
    void resolveRejectsUnauthorizedTeam() {
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(happyCtx);
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.TeamEntry("coach@test.com", 1L, 100L)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void resolveRejectsAlreadyPaid() {
        var paidCtx = new CheckoutContext(
                100L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.PAID,
                new PackageSnapshot(30L, "Team Entry", "TEAM", 10000L),
                true, "CAD");
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(paidCtx);
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.TeamEntry("coach@test.com", 1L, 100L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void resolveRejectsClosedRegistration() {
        var closedCtx = new CheckoutContext(
                100L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.UNPAID,
                new PackageSnapshot(30L, "Team Entry", "TEAM", 10000L),
                false, "CAD");
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(closedCtx);
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.TeamEntry("coach@test.com", 1L, 100L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void resolveRejectsMissingPackage() {
        var noPkgCtx = new CheckoutContext(
                100L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.UNPAID,
                null, true, "CAD");
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(noPkgCtx);
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.TeamEntry("coach@test.com", 1L, 100L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void resolveRejectsZeroPricedPackage() {
        var freeCtx = new CheckoutContext(
                100L, 1L, "Lions", 4L, "Spring Cup",
                RegistrationPaymentStatus.UNPAID,
                new PackageSnapshot(30L, "Team Entry", "TEAM", 0L),
                true, "CAD");
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(freeCtx);
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.TeamEntry("coach@test.com", 1L, 100L)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void settleDispatchesTeamEntryPaidIntent() {
        Payment payment = Payment.builder()
                .id(1L).eventRegistrationId(100L)
                .paymentType("TEAM_ENTRY").description("2 slot(s) — Spring Cup — Lions")
                .build();

        strategy.settle(payment, "cs_settle", Map.of());

        ArgumentCaptor<RegistrationFulfillment> c =
                ArgumentCaptor.forClass(RegistrationFulfillment.class);
        verify(fulfillmentGateway).apply(c.capture());
        assertThat(c.getValue()).isInstanceOf(RegistrationFulfillment.TeamEntryPaid.class);
        assertThat(((RegistrationFulfillment.TeamEntryPaid) c.getValue()).slotsPaid()).isEqualTo(2);
        assertThat(c.getValue().registrationId()).isEqualTo(100L);
    }

    @Test
    void settleDefaultsToOneSlotWhenDescriptionMissing() {
        Payment payment = Payment.builder()
                .id(1L).eventRegistrationId(100L)
                .paymentType("TEAM_ENTRY")
                .build();

        strategy.settle(payment, "cs_settle", Map.of());

        ArgumentCaptor<RegistrationFulfillment> c =
                ArgumentCaptor.forClass(RegistrationFulfillment.class);
        verify(fulfillmentGateway).apply(c.capture());
        assertThat(((RegistrationFulfillment.TeamEntryPaid) c.getValue()).slotsPaid()).isEqualTo(1);
    }
}
