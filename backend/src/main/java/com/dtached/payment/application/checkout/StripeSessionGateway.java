package com.dtached.payment.application.checkout;

import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Internal port over the Stripe SDK. All Stripe session creation, API-key
 * lifecycle, and the shared success/cancel URL convention lives here — no
 * {@code Stripe.*} static calls appear in the orchestrator or strategies.
 *
 * <p>Why a gateway rather than calling {@code Session.create} directly:</p>
 * <ul>
 *   <li>The API-key {@code @PostConstruct} setup used to be repeated in every
 *       Stripe-aware service.</li>
 *   <li>{@link #isConfigured} gates checkout when the secret is a placeholder
 *       (local dev / misconfigured prod) — strategies should not care.</li>
 *   <li>Keeps the Stripe SDK out of the strategies' import list, making unit
 *       tests that mock the gateway trivial.</li>
 * </ul>
 */
@Component
@Slf4j
public class StripeSessionGateway {

    @Value("${stripe.secret-key:sk_test_placeholder}")
    private String stripeSecretKey;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    @PostConstruct
    public void init() {
        Stripe.apiKey = stripeSecretKey;
    }

    /** True iff a real Stripe secret is wired — not null, blank, or placeholder. */
    public boolean isConfigured() {
        return stripeSecretKey != null
                && !stripeSecretKey.isBlank()
                && !stripeSecretKey.contains("placeholder");
    }

    /**
     * Start a {@link SessionCreateParams} with the shared defaults every
     * checkout flow uses: PAYMENT mode, automatic tax enabled, our standard
     * success/cancel query params, and the customer email.
     *
     * <p>Strategies call this, then {@code .addLineItem(...)} and
     * {@code .putMetadata(...)} for their intent-specific payload.</p>
     */
    public SessionCreateParams.Builder baseBuilder(String customerEmail) {
        return SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(customerEmail);
    }

    /**
     * Execute {@code Session.create} or refuse if Stripe is not configured.
     *
     * @throws IllegalStateException  when Stripe is not configured
     * @throws StripeException        on Stripe API failure
     */
    public Session create(SessionCreateParams params) throws StripeException {
        if (!isConfigured()) {
            throw new IllegalStateException(
                    "Payments are not yet available. Please try again later.");
        }
        return Session.create(params);
    }
}
