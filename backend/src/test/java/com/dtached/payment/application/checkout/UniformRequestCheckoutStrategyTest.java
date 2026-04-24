package com.dtached.payment.application.checkout;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.team.domain.entity.Team;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UniformRequestCheckoutStrategyTest {

    @Mock UserService userService;
    @Mock UniformRequestRepository uniformRepo;
    @Mock StripeSessionGateway stripe;

    UniformRequestCheckoutStrategy strategy;

    User coach;
    Team team;
    UniformRequest req;

    @BeforeEach
    void setUp() {
        strategy = new UniformRequestCheckoutStrategy(userService, uniformRepo, stripe);
        coach = User.builder().id(1L).email("coach@x.com").build();
        team = Team.builder().id(5L).name("Raiders").build();
        req = UniformRequest.builder()
                .id(9L)
                .team(team)
                .submittedBy(coach)
                .status(UniformRequestStatus.QUOTED)
                .quoteAmountCents(65000)
                .quoteCurrency("CAD")
                .build();

        lenient().when(stripe.baseBuilder("coach@x.com"))
                .thenReturn(SessionCreateParams.builder()
                        .setMode(SessionCreateParams.Mode.PAYMENT)
                        .setSuccessUrl("https://x/s")
                        .setCancelUrl("https://x/c")
                        .setCustomerEmail("coach@x.com"));
        lenient().when(stripe.baseBuilder("other@x.com"))
                .thenReturn(SessionCreateParams.builder()
                        .setMode(SessionCreateParams.Mode.PAYMENT)
                        .setSuccessUrl("https://x/s")
                        .setCancelUrl("https://x/c")
                        .setCustomerEmail("other@x.com"));
    }

    @Test
    void intentTypeIsUniformRequestPayment() {
        assertThat(strategy.intentType())
                .isEqualTo(CheckoutIntent.UniformRequestPayment.class);
    }

    @Test
    void resolveBuildsDraftPaymentWithDynamicAmount() {
        when(userService.findByEmail("coach@x.com")).thenReturn(coach);
        when(uniformRepo.findById(9L)).thenReturn(Optional.of(req));

        ResolvedCheckout out = strategy.resolve(
                new CheckoutIntent.UniformRequestPayment("coach@x.com", 9L));

        assertThat(out.amountCents()).isEqualTo(65000L);
        assertThat(out.currency()).isEqualTo("CAD");
        assertThat(out.drafts()).hasSize(1);

        Payment draft = out.drafts().get(0);
        assertThat(draft.getPaymentType()).isEqualTo("UNIFORM_REQUEST");
        assertThat(draft.getAmountCents()).isEqualTo(65000);
        assertThat(draft.getCurrency()).isEqualTo("CAD");
        assertThat(draft.getStatus()).isEqualTo("PENDING");
        assertThat(draft.getTeam().getId()).isEqualTo(5L);
        assertThat(draft.getUser().getId()).isEqualTo(1L);
    }

    @Test
    void resolveRejectsNonQuotedStatus() {
        req.setStatus(UniformRequestStatus.PENDING);
        when(userService.findByEmail("coach@x.com")).thenReturn(coach);
        when(uniformRepo.findById(9L)).thenReturn(Optional.of(req));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.UniformRequestPayment("coach@x.com", 9L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not quoted");
    }

    @Test
    void resolveRejectsMissingRequest() {
        when(userService.findByEmail("coach@x.com")).thenReturn(coach);
        when(uniformRepo.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.UniformRequestPayment("coach@x.com", 9L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not found");
    }

    @Test
    void resolveRejectsForeignCoach() {
        User other = User.builder().id(2L).email("other@x.com").build();
        when(userService.findByEmail("other@x.com")).thenReturn(other);
        when(uniformRepo.findById(9L)).thenReturn(Optional.of(req));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.UniformRequestPayment("other@x.com", 9L)))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void resolveRejectsZeroAmount() {
        req.setQuoteAmountCents(0);
        when(userService.findByEmail("coach@x.com")).thenReturn(coach);
        when(uniformRepo.findById(9L)).thenReturn(Optional.of(req));

        assertThatThrownBy(() -> strategy.resolve(
                new CheckoutIntent.UniformRequestPayment("coach@x.com", 9L)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Quote amount");
    }

    @Test
    void settleStampsPaymentOnUniformRequest() {
        Payment payment = Payment.builder().id(77L).paymentType("UNIFORM_REQUEST").build();
        when(uniformRepo.findById(9L)).thenReturn(Optional.of(req));

        strategy.settle(payment, "cs_settle", Map.of("uniform_request_id", "9"));

        ArgumentCaptor<UniformRequest> captor = ArgumentCaptor.forClass(UniformRequest.class);
        verify(uniformRepo).save(captor.capture());
        assertThat(captor.getValue().getPayment()).isEqualTo(payment);
    }

    @Test
    void settleIgnoresMissingMetadata() {
        Payment payment = Payment.builder().id(77L).paymentType("UNIFORM_REQUEST").build();

        strategy.settle(payment, "cs_settle", Map.of());

        verify(uniformRepo, never()).findById(org.mockito.ArgumentMatchers.anyLong());
        verify(uniformRepo, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void settleIgnoresUnparseableId() {
        Payment payment = Payment.builder().id(77L).paymentType("UNIFORM_REQUEST").build();

        strategy.settle(payment, "cs_settle", Map.of("uniform_request_id", "not-a-number"));

        verify(uniformRepo, never()).findById(org.mockito.ArgumentMatchers.anyLong());
    }
}
