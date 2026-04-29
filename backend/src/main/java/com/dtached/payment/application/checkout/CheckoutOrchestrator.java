package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Intent-driven checkout orchestrator (RFC C2, #331).
 *
 * <p>Replaces the 4 near-parallel {@code createXxxCheckout} methods that used
 * to live on {@code PaymentService}. Each {@link CheckoutIntent} variant maps
 * to a single {@link CheckoutStrategy} bean, looked up by intent class.</p>
 *
 * <h3>Flow — start()</h3>
 * <ol>
 *   <li>Strategy {@code resolve(intent)} runs auth + pricing and produces
 *       {@link ResolvedCheckout} (Stripe params + draft payments).</li>
 *   <li>{@link StripeSessionGateway#create} creates the Stripe session.</li>
 *   <li>{@link PaymentDraftWriter#persist} saves the draft rows, stamping
 *       the Stripe session id.</li>
 *   <li>A {@link CheckoutSession} result — caller maps to wire shape.</li>
 * </ol>
 *
 * <h3>Flow — settle()</h3>
 * <p>Called by the webhook path on {@code checkout.session.completed}.
 * Symmetric with start():</p>
 * <ol>
 *   <li>Look up all payments for the session id (single or bulk).</li>
 *   <li>For each PENDING payment: flip to COMPLETED + stamp payment-intent.</li>
 *   <li>Dispatch to the appropriate strategy's {@link CheckoutStrategy#settle}
 *       using the payment row's {@code paymentType} — bulk sessions fan out
 *       per row.</li>
 * </ol>
 *
 * <p>This class is NOT {@code final} because it's a Spring-proxied bean; the
 * CGLIB proxy requires an extensible concrete class (see RFC A lesson).</p>
 */
@Service
@Slf4j
public class CheckoutOrchestrator {

    private final Map<Class<? extends CheckoutIntent>, CheckoutStrategy<?>> registry;
    /** Keyed by intent class simple name; used by settle() via paymentTypeFallback, not via IntentEnvelope. */
    private final Map<String, CheckoutStrategy<?>> registryBySimpleName;
    /** Fallback for settle(): maps per-row paymentType → strategy class simple name. */
    private final Map<String, String> paymentTypeFallback;

    private final StripeSessionGateway stripe;
    private final PaymentDraftWriter draftWriter;
    private final PaymentRepository paymentRepository;

    public CheckoutOrchestrator(
            List<CheckoutStrategy<?>> strategies,
            StripeSessionGateway stripe,
            PaymentDraftWriter draftWriter,
            PaymentRepository paymentRepository) {
        this.stripe = stripe;
        this.draftWriter = draftWriter;
        this.paymentRepository = paymentRepository;

        Map<Class<? extends CheckoutIntent>, CheckoutStrategy<?>> byClass = new HashMap<>();
        Map<String, CheckoutStrategy<?>> bySimple = new HashMap<>();
        for (CheckoutStrategy<?> s : strategies) {
            @SuppressWarnings("unchecked")
            Class<? extends CheckoutIntent> key = (Class<? extends CheckoutIntent>) s.intentType();
            byClass.put(key, s);
            bySimple.put(key.getSimpleName(), s);
        }
        this.registry = Map.copyOf(byClass);
        this.registryBySimpleName = Map.copyOf(bySimple);

        // Per-row settlement fallback: when a bulk session lands, each row's
        // paymentType drives which strategy's settle() runs.
        this.paymentTypeFallback = Map.of(
                "PLAYER_CARD_SELF",    CheckoutIntent.PlayerCardSelf.class.getSimpleName(),
                "PLAYER_CARD_BY_COACH", CheckoutIntent.PlayerCardByCoach.class.getSimpleName(),
                "TEAM_ENTRY",          CheckoutIntent.TeamEntry.class.getSimpleName(),
                "PLAYER_EVENT_ENTRY",  CheckoutIntent.TeamEntry.class.getSimpleName(),
                "PACKAGE_UPGRADE",     CheckoutIntent.PackageUpgrade.class.getSimpleName(),
                "UNIFORM_REQUEST",     CheckoutIntent.UniformRequestPayment.class.getSimpleName());
    }

    /** Proxy convenience: does the underlying Stripe gateway have a real key? */
    public boolean isStripeConfigured() {
        return stripe.isConfigured();
    }

    // ─── START ───────────────────────────────────────────────

    /**
     * Create a Stripe checkout session for the given intent and persist the
     * PENDING {@link Payment} row(s).
     *
     * @throws IllegalStateException   Stripe is not configured, or no strategy matches
     * @throws StripeException         any Stripe API failure
     */
    @Transactional
    public CheckoutSession start(CheckoutIntent intent) throws StripeException {
        @SuppressWarnings("unchecked")
        CheckoutStrategy<CheckoutIntent> strategy =
                (CheckoutStrategy<CheckoutIntent>) registry.get(intent.getClass());
        if (strategy == null) {
            throw new IllegalStateException(
                    "No CheckoutStrategy registered for " + intent.getClass().getSimpleName());
        }

        ResolvedCheckout resolved = strategy.resolve(intent);
        Session session = stripe.create(resolved.stripeParams());

        List<Payment> saved = draftWriter.persist(resolved.drafts(), session.getId());

        Long primaryId = saved.isEmpty() ? null : saved.get(0).getId();
        log.info("Checkout started: intent={}, session={}, primaryPayment={}, amount={}c",
                intent.getClass().getSimpleName(), session.getId(), primaryId,
                resolved.amountCents());

        return new CheckoutSession(
                session.getId(), session.getUrl(), primaryId,
                resolved.amountCents(), resolved.currency());
    }

    // ─── SETTLE ──────────────────────────────────────────────

    /**
     * Called by the Stripe webhook path on {@code checkout.session.completed}.
     *
     * <p>Flips every PENDING payment tied to the session to COMPLETED, stamps
     * {@code payment_intent_id}, and dispatches to the per-row strategy's
     * {@link CheckoutStrategy#settle}. Already-COMPLETED rows are skipped
     * (webhook retry idempotency).</p>
     *
     * @return the list of payments that were settled by this call (excludes
     *         already-completed rows). Empty list means nothing was done.
     */
    @Transactional
    public List<Payment> settle(Session session) {
        return settleWithOutcome(session).settledPayments();
    }

    /**
     * Variant of {@link #settle(Session)} that also reports counts for the
     * other branches — used by the admin Stripe-replay endpoint (#943) so the
     * UI can show "X already completed / Y not found" instead of just the
     * happy-path count.
     */
    @Transactional
    public SettleOutcome settleWithOutcome(Session session) {
        String stripeSessionId = session.getId();
        List<Payment> payments = paymentRepository.findAllByStripeSessionId(stripeSessionId);
        if (payments.isEmpty()) {
            log.warn("No payment found for session: {}", stripeSessionId);
            return new SettleOutcome(List.of(), 0, 0, 1);
        }

        Map<String, String> metadata = session.getMetadata();
        List<Payment> settled = new ArrayList<>(payments.size());
        int alreadyCompleted = 0;

        for (Payment payment : payments) {
            if ("COMPLETED".equals(payment.getStatus())) {
                log.info("Skipping already-completed payment {} for session {}",
                        payment.getId(), stripeSessionId);
                alreadyCompleted++;
                continue;
            }

            payment.markPaid();
            payment.setStripePaymentIntentId(session.getPaymentIntent());
            paymentRepository.save(payment);

            // Per-row dispatch: each row's paymentType picks its strategy,
            // independent of the session-level intent metadata (which might
            // say COACH_BULK for a composite session).
            dispatchSettle(payment, stripeSessionId, metadata);

            settled.add(payment);
        }

        log.info("Settled {} of {} payment(s) for session {}",
                settled.size(), payments.size(), stripeSessionId);
        return new SettleOutcome(settled, settled.size(), alreadyCompleted, 0);
    }

    /** Per-session settlement breakdown for telemetry / the reconcile endpoint. */
    public record SettleOutcome(
            List<Payment> settledPayments,
            int settled,
            int alreadyCompleted,
            int notFound
    ) {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void dispatchSettle(Payment payment, String sessionId, Map<String, String> metadata) {
        String simpleName = paymentTypeFallback.get(payment.getPaymentType());
        if (simpleName == null) {
            log.warn("No settle strategy for paymentType={} (payment {})",
                    payment.getPaymentType(), payment.getId());
            return;
        }
        CheckoutStrategy strategy = registryBySimpleName.get(simpleName);
        if (strategy == null) {
            log.warn("Registered strategy {} missing at settle time (payment {})",
                    simpleName, payment.getId());
            return;
        }
        strategy.settle(payment, sessionId, metadata);
    }
}
