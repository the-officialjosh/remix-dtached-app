package com.dtached.payment.port;

/**
 * The complete, flattened view of an event registration that the Payment module
 * needs to decide "may I start a Stripe session for this?".
 *
 * <p>Populated by the adapter via a single {@code JOIN FETCH} query so the
 * Payment service never triggers lazy-load traversal across 3-4 Event entities.</p>
 *
 * <p>Fields intentionally include the minimum needed for:</p>
 * <ul>
 *     <li>Authorization cross-check (teamId)</li>
 *     <li>Stripe line-item naming (teamName, eventName)</li>
 *     <li>Idempotency guard (paymentStatus)</li>
 *     <li>Registration-open guard (registrationOpen) — previously NOT checked,
 *         see RFC C1 "what the adapter hides"</li>
 *     <li>Pricing (selectedPackage)</li>
 *     <li>Currency formatting (currency)</li>
 * </ul>
 *
 * @param registrationId   the {@code EventRegistration.id}
 * @param teamId           the owning team id (used for auth)
 * @param teamName         customer-facing team name
 * @param eventId          the event id
 * @param eventName        customer-facing event name
 * @param paymentStatus    projection of {@code EventRegistration.paymentStatus}
 * @param selectedPackage  flattened package snapshot; {@code null} if none selected
 * @param registrationOpen {@code true} iff event is PUBLISHED and deadline not passed
 * @param currency         ISO 4217 currency code (currently always {@code "CAD"})
 */
public record CheckoutContext(
        long registrationId,
        long teamId,
        String teamName,
        long eventId,
        String eventName,
        RegistrationPaymentStatus paymentStatus,
        PackageSnapshot selectedPackage,
        boolean registrationOpen,
        String currency
) {
}
