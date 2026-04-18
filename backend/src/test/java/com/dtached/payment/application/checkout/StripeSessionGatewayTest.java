package com.dtached.payment.application.checkout;

import com.stripe.Stripe;
import com.stripe.param.checkout.SessionCreateParams;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StripeSessionGatewayTest {

    @Test
    void isConfiguredReturnsFalseForPlaceholder() {
        var gateway = new StripeSessionGateway();
        ReflectionTestUtils.setField(gateway, "stripeSecretKey", "sk_test_placeholder");
        ReflectionTestUtils.setField(gateway, "frontendUrl", "http://localhost:3000");

        assertThat(gateway.isConfigured()).isFalse();
    }

    @Test
    void isConfiguredReturnsFalseForBlank() {
        var gateway = new StripeSessionGateway();
        ReflectionTestUtils.setField(gateway, "stripeSecretKey", "");
        ReflectionTestUtils.setField(gateway, "frontendUrl", "http://localhost:3000");

        assertThat(gateway.isConfigured()).isFalse();
    }

    @Test
    void isConfiguredReturnsFalseForNull() {
        var gateway = new StripeSessionGateway();
        ReflectionTestUtils.setField(gateway, "stripeSecretKey", null);
        ReflectionTestUtils.setField(gateway, "frontendUrl", "http://localhost:3000");

        assertThat(gateway.isConfigured()).isFalse();
    }

    @Test
    void isConfiguredReturnsTrueForRealKey() {
        var gateway = new StripeSessionGateway();
        ReflectionTestUtils.setField(gateway, "stripeSecretKey", "sk_test_configured");
        ReflectionTestUtils.setField(gateway, "frontendUrl", "http://localhost:3000");

        assertThat(gateway.isConfigured()).isTrue();
    }

    @Test
    void initPopulatesStripeApiKey() {
        var gateway = new StripeSessionGateway();
        ReflectionTestUtils.setField(gateway, "stripeSecretKey", "sk_test_init_key");
        ReflectionTestUtils.setField(gateway, "frontendUrl", "http://localhost:3000");

        gateway.init();

        assertThat(Stripe.apiKey).isEqualTo("sk_test_init_key");
    }

    @Test
    void baseBuilderSetsModePaymentAutomaticTaxSuccessAndCancelAndEmail() {
        var gateway = new StripeSessionGateway();
        ReflectionTestUtils.setField(gateway, "stripeSecretKey", "sk_test_configured");
        ReflectionTestUtils.setField(gateway, "frontendUrl", "https://app.example.com");

        SessionCreateParams params = gateway.baseBuilder("customer@test.com").build();

        // SessionCreateParams exposes fields as getters after build()
        assertThat(params.getMode()).isEqualTo(SessionCreateParams.Mode.PAYMENT);
        assertThat(params.getSuccessUrl()).isEqualTo("https://app.example.com?payment=success");
        assertThat(params.getCancelUrl()).isEqualTo("https://app.example.com?payment=cancelled");
        assertThat(params.getCustomerEmail()).isEqualTo("customer@test.com");
        assertThat(params.getAutomaticTax()).isNotNull();
    }

    @Test
    void createFailsLoudlyWhenStripeNotConfigured() {
        var gateway = new StripeSessionGateway();
        ReflectionTestUtils.setField(gateway, "stripeSecretKey", "sk_test_placeholder");
        ReflectionTestUtils.setField(gateway, "frontendUrl", "http://localhost:3000");

        var params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl("https://x/s")
                .setCancelUrl("https://x/c")
                .build();

        // The gateway should refuse to call Stripe when misconfigured. We check
        // the precondition — the actual Stripe.Session.create call is not hit.
        assertThatThrownBy(() -> gateway.create(params))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not yet available");
    }
}
