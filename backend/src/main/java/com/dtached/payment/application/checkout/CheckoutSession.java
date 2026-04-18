package com.dtached.payment.application.checkout;

import java.util.Map;
import java.util.Objects;

/**
 * Result of a successful {@link CheckoutOrchestrator#start} call: enough for
 * the browser to redirect to Stripe's hosted checkout page and enough for
 * audit / logging to correlate back to a {@code Payment} row.
 *
 * <p>The existing REST contract returned a {@code Map<String,String>} of
 * {@code {sessionId, url}}. {@link #toClientMap()} preserves that shape so the
 * controller layer can switch to this record without a breaking change on the
 * wire.</p>
 *
 * @param stripeSessionId Stripe's {@code cs_...} session id
 * @param redirectUrl     the URL the client should navigate to
 * @param paymentId       primary {@code Payment.id}; {@code null} for bulk
 *                        sessions where no single row is the "primary"
 * @param amountCents     total charge in cents (useful for audit logs)
 * @param currency        ISO 4217 currency code (e.g. {@code CAD})
 */
public record CheckoutSession(
        String stripeSessionId,
        String redirectUrl,
        Long paymentId,
        long amountCents,
        String currency
) {
    public CheckoutSession {
        Objects.requireNonNull(stripeSessionId, "stripeSessionId");
        Objects.requireNonNull(redirectUrl, "redirectUrl");
        Objects.requireNonNull(currency, "currency");
    }

    /**
     * Backward-compat projection: the controller contract pre-C2 returned a
     * {@code Map<String,String>} of {@code sessionId}/{@code url}. This keeps
     * the frontend untouched.
     */
    public Map<String, String> toClientMap() {
        return Map.of("sessionId", stripeSessionId, "url", redirectUrl);
    }
}
