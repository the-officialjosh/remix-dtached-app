package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ResolvedCheckoutTest {

    @Test
    void holdsStripeParamsAndDraftsAndTotals() {
        var params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://x/s")
                .setCancelUrl("https://x/c")
                .build();
        var draft = Payment.builder().amountCents(2500).currency("CAD").build();

        var resolved = new ResolvedCheckout(params, List.of(draft), 2500L, "CAD");

        assertThat(resolved.stripeParams()).isSameAs(params);
        assertThat(resolved.drafts()).containsExactly(draft);
        assertThat(resolved.amountCents()).isEqualTo(2500L);
        assertThat(resolved.currency()).isEqualTo("CAD");
    }

    @Test
    void rejectsEmptyDrafts() {
        var params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://x/s")
                .setCancelUrl("https://x/c")
                .build();

        assertThrows(IllegalArgumentException.class,
                () -> new ResolvedCheckout(params, List.of(), 0L, "CAD"));
    }

    @Test
    void draftsAreCopiedDefensively() {
        var params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://x/s")
                .setCancelUrl("https://x/c")
                .build();

        var original = new java.util.ArrayList<Payment>();
        original.add(Payment.builder().amountCents(2500).currency("CAD").build());
        var resolved = new ResolvedCheckout(params, original, 2500L, "CAD");

        original.clear();

        assertThat(resolved.drafts()).hasSize(1);
    }
}
