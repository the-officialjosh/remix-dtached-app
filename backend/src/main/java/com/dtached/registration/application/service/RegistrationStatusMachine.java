package com.dtached.registration.application.service;

import java.util.Map;
import java.util.Set;

/**
 * Central authority on legal registration-status transitions.
 *
 * <p>Previously the old {@code EventRegistrationService#updateRegistrationStatus} accepted any
 * string and blindly wrote it; admins could move REJECTED back to ACCEPTED or invent new
 * statuses. This class gates transitions in one place, shared by team + individual handlers.
 *
 * <p>States:
 * <ul>
 *   <li>{@code PENDING} — initial</li>
 *   <li>{@code ACCEPTED} — admin approved (canonical)</li>
 *   <li>{@code APPROVED} — legacy synonym of ACCEPTED; the production frontend
 *       (RegistrationSection.tsx) sends this string for admin "Accept" actions and
 *       existing DB rows have it. Treated as a peer state with the same legal targets
 *       as ACCEPTED — no migration required.</li>
 *   <li>{@code CONFIRMED} — written by {@code PaymentFulfillmentService} when a Stripe
 *       payment succeeds. Bypasses this machine on write but must be a recognised
 *       <em>current</em> state so that admin {@code cancel()} / refund flows can transition
 *       it.</li>
 *   <li>{@code REJECTED} — admin denied (terminal)</li>
 *   <li>{@code CANCELLED} — terminal; reached by cancel()</li>
 * </ul>
 */
final class RegistrationStatusMachine {

    static final String PENDING = "PENDING";
    static final String ACCEPTED = "ACCEPTED";
    static final String APPROVED = "APPROVED";   // legacy alias of ACCEPTED — see Javadoc
    static final String CONFIRMED = "CONFIRMED"; // written by payment fulfillment
    static final String REJECTED = "REJECTED";
    static final String CANCELLED = "CANCELLED";

    private static final Map<String, Set<String>> LEGAL_TRANSITIONS = Map.of(
            PENDING,   Set.of(PENDING, ACCEPTED, APPROVED, REJECTED, CANCELLED),
            ACCEPTED,  Set.of(ACCEPTED, CANCELLED),
            APPROVED,  Set.of(APPROVED, CANCELLED),  // peer of ACCEPTED — same exits
            CONFIRMED, Set.of(CONFIRMED, CANCELLED), // post-payment; only refund-cancellable
            REJECTED,  Set.of(REJECTED),
            CANCELLED, Set.of(CANCELLED)
    );

    private RegistrationStatusMachine() {}

    /**
     * Assert that moving {@code current} → {@code target} is legal.
     *
     * @throws IllegalArgumentException if either status is not a known state
     * @throws IllegalStateException    if the transition is disallowed (e.g. terminal state)
     */
    static void requireLegalTransition(String current, String target) {
        if (current == null || target == null) {
            throw new IllegalArgumentException("Registration status cannot be null");
        }
        if (!LEGAL_TRANSITIONS.containsKey(current)) {
            throw new IllegalArgumentException("Unknown current status: " + current);
        }
        if (!LEGAL_TRANSITIONS.containsKey(target)) {
            throw new IllegalArgumentException("Unknown target status: " + target);
        }
        if (!LEGAL_TRANSITIONS.get(current).contains(target)) {
            throw new IllegalStateException(
                    "Illegal registration transition: " + current + " -> " + target);
        }
    }
}
