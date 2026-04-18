package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.port.CheckoutContext;
import com.dtached.event.port.EventQueryPort;
import com.dtached.event.port.PackageQuote;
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

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PackageUpgradeCheckoutStrategyTest {

    @Mock private UserService userService;
    @Mock private EventQueryPort eventQueryPort;
    @Mock private RegistrationFulfillmentGateway fulfillmentGateway;
    @Mock private StripeSessionGateway stripe;
    @Mock private TeamRepository teamRepository;

    @InjectMocks private PackageUpgradeCheckoutStrategy strategy;

    private final User coach = User.builder().id(7L).email("coach@test.com").build();
    private final Team team = Team.builder().id(1L).name("Lions").build();

    private CheckoutContext ctx(RegistrationPaymentStatus status) {
        return new CheckoutContext(
                100L, 1L, "Lions", 4L, "Spring Cup",
                status,
                new PackageSnapshot(30L, "Team Entry", "TEAM", 10000L),
                true, "CAD");
    }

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
    void intentTypeIsPackageUpgrade() {
        assertThat(strategy.intentType()).isEqualTo(CheckoutIntent.PackageUpgrade.class);
    }

    @Test
    void resolveBuildsUpgradeWithDifferenceAmount() {
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(ctx(RegistrationPaymentStatus.UNPAID));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(true);
        when(eventQueryPort.quotePackage(31L, 100L)).thenReturn(
                new PackageQuote(30L, 31L, 3000L, "Upgrade: Team Entry -> Team Entry + Uniforms — Spring Cup"));
        when(teamRepository.findById(1L)).thenReturn(Optional.of(team));

        ResolvedCheckout resolved = strategy.resolve(
                new CheckoutIntent.PackageUpgrade("coach@test.com", 1L, 100L, 31L));

        assertThat(resolved.amountCents()).isEqualTo(3000L);
        assertThat(resolved.drafts()).hasSize(1);
        Payment draft = resolved.drafts().get(0);
        assertThat(draft.getPaymentType()).isEqualTo("PACKAGE_UPGRADE");
        assertThat(draft.getAmountCents()).isEqualTo(3000);
        assertThat(draft.getTeam().getId()).isEqualTo(1L);
        assertThat(draft.getEventRegistrationId()).isEqualTo(100L);
    }

    @Test
    void resolveRejectsMismatchedTeam() {
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(ctx(RegistrationPaymentStatus.UNPAID));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.PackageUpgrade("coach@test.com", 999L, 100L, 31L)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resolveRejectsUnauthorized() {
        when(userService.findByEmail("coach@test.com")).thenReturn(coach);
        when(eventQueryPort.loadCheckoutContext(100L, 7L)).thenReturn(ctx(RegistrationPaymentStatus.UNPAID));
        when(eventQueryPort.isTeamAuthorized(7L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.PackageUpgrade("coach@test.com", 1L, 100L, 31L)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void settleWithValidMetadataDispatchesPackageUpgradedIntent() {
        Payment payment = Payment.builder()
                .id(1L).eventRegistrationId(100L).paymentType("PACKAGE_UPGRADE").build();

        strategy.settle(payment, "cs_settle", Map.of("new_package_id", "31"));

        ArgumentCaptor<RegistrationFulfillment> c =
                ArgumentCaptor.forClass(RegistrationFulfillment.class);
        verify(fulfillmentGateway).apply(c.capture());
        assertThat(c.getValue()).isInstanceOf(RegistrationFulfillment.PackageUpgraded.class);
        assertThat(((RegistrationFulfillment.PackageUpgraded) c.getValue()).newPackageId()).isEqualTo(31L);
    }

    @Test
    void settleWithoutNewPackageIdSkipsDispatch() {
        Payment payment = Payment.builder()
                .id(1L).eventRegistrationId(100L).paymentType("PACKAGE_UPGRADE").build();

        strategy.settle(payment, "cs_settle", Map.of());

        verifyNoInteractions(fulfillmentGateway);
    }

    @Test
    void settleWithNonNumericNewPackageIdSkipsDispatch() {
        Payment payment = Payment.builder()
                .id(1L).eventRegistrationId(100L).paymentType("PACKAGE_UPGRADE").build();

        strategy.settle(payment, "cs_settle", Map.of("new_package_id", "not-a-number"));

        verifyNoInteractions(fulfillmentGateway);
    }
}
