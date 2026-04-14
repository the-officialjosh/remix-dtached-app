package com.dtached.payment.checkout;

import com.dtached.model.Payment;
import com.dtached.model.User;
import com.dtached.payment.port.CheckoutContext;
import com.dtached.payment.port.EventGateway;
import com.dtached.payment.port.PackageQuote;
import com.dtached.payment.port.PackageSnapshot;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.payment.port.RegistrationPaymentStatus;
import com.dtached.repository.UserRepository;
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

    @Mock private UserRepository userRepository;
    @Mock private EventGateway eventGateway;
    @Mock private RegistrationFulfillmentGateway fulfillmentGateway;
    @Mock private StripeSessionGateway stripe;

    @InjectMocks private PackageUpgradeCheckoutStrategy strategy;

    private final User coach = User.builder().id(7L).email("coach@test.com").build();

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
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(eventGateway.loadCheckoutContext(100L, 7L)).thenReturn(ctx(RegistrationPaymentStatus.UNPAID));
        when(eventGateway.isTeamAuthorized(7L, 1L)).thenReturn(true);
        when(eventGateway.quotePackage(31L, 100L)).thenReturn(
                new PackageQuote(30L, 31L, 3000L, "Upgrade: Team Entry -> Team Entry + Uniforms — Spring Cup"));

        ResolvedCheckout resolved = strategy.resolve(
                new CheckoutIntent.PackageUpgrade("coach@test.com", 1L, 100L, 31L));

        assertThat(resolved.amountCents()).isEqualTo(3000L);
        assertThat(resolved.drafts()).hasSize(1);
        Payment draft = resolved.drafts().get(0);
        assertThat(draft.getPaymentType()).isEqualTo("PACKAGE_UPGRADE");
        assertThat(draft.getAmountCents()).isEqualTo(3000);
        assertThat(draft.getTeamId()).isEqualTo(1L);
        assertThat(draft.getEventRegistrationId()).isEqualTo(100L);
    }

    @Test
    void resolveRejectsMismatchedTeam() {
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(eventGateway.loadCheckoutContext(100L, 7L)).thenReturn(ctx(RegistrationPaymentStatus.UNPAID));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.PackageUpgrade("coach@test.com", 999L, 100L, 31L)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void resolveRejectsUnauthorized() {
        when(userRepository.findByEmail("coach@test.com")).thenReturn(Optional.of(coach));
        when(eventGateway.loadCheckoutContext(100L, 7L)).thenReturn(ctx(RegistrationPaymentStatus.UNPAID));
        when(eventGateway.isTeamAuthorized(7L, 1L)).thenReturn(false);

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
