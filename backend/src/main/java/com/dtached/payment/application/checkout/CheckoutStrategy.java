package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.team.domain.entity.Team;
import com.dtached.player.domain.entity.Player;

/**
 * SPI for one-of-N checkout types. Each {@link CheckoutIntent} variant has
 * exactly one strategy bean — the orchestrator looks it up by
 * {@link #intentType()} and dispatches.
 *
 * <p><strong>Contract:</strong></p>
 * <ol>
 *   <li>{@link #resolve} runs all authorization + pricing lookups and builds
 *       the final Stripe params + draft {@link Payment}(s). Throws
 *       {@link org.springframework.security.access.AccessDeniedException} or
 *       {@link IllegalStateException} on policy violations.</li>
 *   <li>The orchestrator hands the result to
 *       {@link StripeSessionGateway#create} + {@link PaymentDraftWriter#persist}
 *       — strategies never touch Stripe or {@code PaymentRepository} directly.</li>
 *   <li>{@link #settle} is called by the webhook path once the Stripe session
 *       is complete — the strategy applies intent-specific side effects
 *       (e.g. mark player verified, route through fulfillment gateway).</li>
 * </ol>
 *
 * <p>Strategies are {@code @Component}-scanned; the orchestrator accepts them
 * as a {@code List} at construction time and indexes them by
 * {@link #intentType()}.</p>
 *
 * @param <I> the specific intent type this strategy handles
 */
public interface CheckoutStrategy<I extends CheckoutIntent> {

    /** The intent class this strategy handles. Used as the registry key. */
    Class<I> intentType();

    /**
     * Run authorization + pricing + build Stripe params + build draft payments.
     *
     * @param intent the checkout request
     * @return a fully-built {@link ResolvedCheckout}
     * @throws org.springframework.security.access.AccessDeniedException if the
     *         actor may not perform this checkout
     * @throws IllegalStateException                                     on any
     *         business-rule violation (already paid, registration closed,
     *         missing package, …)
     */
    ResolvedCheckout resolve(I intent);

    /**
     * Apply intent-specific settlement side effects after the payment row has
     * been flipped to {@code COMPLETED}.
     *
     * <p>Team-entry → route a {@code TeamEntryPaid} intent through the
     * fulfillment gateway. Player-card → mark player verified. Package-upgrade
     * → route a {@code PackageUpgraded} intent.</p>
     *
     * @param payment            the just-completed payment row
     * @param stripeSessionId    the Stripe session that triggered settlement
     *                           (for logs / metadata lookup)
     * @param stripeMetadata     session metadata — strategies may use this to
     *                           recover intent-specific details that weren't
     *                           persisted on the payment row (e.g. the new
     *                           package id for a package upgrade)
     */
    void settle(Payment payment, String stripeSessionId, java.util.Map<String, String> stripeMetadata);
}
