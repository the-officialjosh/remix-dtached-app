package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.stripe.param.checkout.SessionCreateParams;

import java.util.List;
import java.util.Objects;

/**
 * The output of a {@link CheckoutStrategy}'s resolve + draft + params passes,
 * bundled into a single value so the orchestrator can feed it straight into
 * the Stripe gateway and the payment writer.
 *
 * <p>Distinct from {@link com.dtached.event.port.CheckoutContext}, which is
 * the <em>input</em> DTO the {@link com.dtached.event.port.EventQueryPort}
 * adapter returns. This type
 * is the checkout layer's <em>output</em> — composed of one-or-more payment
 * drafts (bulk checkout produces several) plus the fully-built Stripe params.
 * </p>
 *
 * @param stripeParams the complete {@code SessionCreateParams} ready to send
 *                     to Stripe
 * @param drafts       one or more {@link Payment} rows to persist as
 *                     {@code PENDING}; the orchestrator stamps them with the
 *                     Stripe session id after Stripe responds
 * @param amountCents  total charge in cents (sum of all draft amounts)
 * @param currency     ISO 4217 currency code
 */
public record ResolvedCheckout(
        SessionCreateParams stripeParams,
        List<Payment> drafts,
        long amountCents,
        String currency
) {
    public ResolvedCheckout {
        Objects.requireNonNull(stripeParams, "stripeParams");
        Objects.requireNonNull(drafts, "drafts");
        Objects.requireNonNull(currency, "currency");
        if (drafts.isEmpty()) {
            throw new IllegalArgumentException("drafts must not be empty");
        }
        drafts = List.copyOf(drafts);
    }
}
