package com.dtached.payment.application.checkout;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Result of {@link CheckoutOrchestrator#start}. Controllers project this
 * record to the {sessionId,url} map the Stripe JS SDK expects.
 */
class CheckoutSessionTest {

    @Test
    void fieldsExposedToCaller() {
        var session = new CheckoutSession(
                "cs_test_abc", "https://stripe.com/pay/abc", 1001L, 5000L, "CAD");

        assertThat(session.stripeSessionId()).isEqualTo("cs_test_abc");
        assertThat(session.redirectUrl()).isEqualTo("https://stripe.com/pay/abc");
        assertThat(session.paymentId()).isEqualTo(1001L);
        assertThat(session.amountCents()).isEqualTo(5000L);
        assertThat(session.currency()).isEqualTo("CAD");
    }

    @Test
    void toClientMapMatchesLegacyStripeShape() {
        // Backward compat: endpoints used to return {sessionId, url} — the
        // orchestrator-era controller projects CheckoutSession to the same map.
        var session = new CheckoutSession(
                "cs_test_abc", "https://stripe.com/pay/abc", 1001L, 5000L, "CAD");

        Map<String, String> map = session.toClientMap();

        assertThat(map)
                .containsEntry("sessionId", "cs_test_abc")
                .containsEntry("url", "https://stripe.com/pay/abc")
                .hasSize(2);
    }

    @Test
    void bulkConstructorCanOmitPaymentId() {
        // For bulk checkout, there's no single primary payment id — the
        // orchestrator may pass null and the controller's map projection
        // tolerates it.
        var session = new CheckoutSession(
                "cs_bulk", "https://stripe.com/pay/bulk", null, 12500L, "CAD");

        assertThat(session.paymentId()).isNull();
        assertThat(session.toClientMap())
                .containsEntry("sessionId", "cs_bulk")
                .containsEntry("url", "https://stripe.com/pay/bulk");
    }

    @Test
    void rejectsNullRequiredFields() {
        assertThrows(NullPointerException.class,
                () -> new CheckoutSession(null, "url", 1L, 1L, "CAD"));
        assertThrows(NullPointerException.class,
                () -> new CheckoutSession("id", null, 1L, 1L, "CAD"));
        assertThrows(NullPointerException.class,
                () -> new CheckoutSession("id", "url", 1L, 1L, null));
    }
}
