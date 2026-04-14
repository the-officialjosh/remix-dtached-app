package com.dtached.payment.port;

/**
 * Sealed command describing "a payment happened — update this registration".
 *
 * <p>Sent from {@code PaymentFulfillmentService} (Payment module) to the
 * {@link RegistrationFulfillmentGateway} adapter (Event module). The adapter
 * uses Java 21 pattern-matching {@code switch} to dispatch to the correct
 * state transition.</p>
 *
 * <p>Why sealed instead of string/enum codes?</p>
 * <ul>
 *     <li>Compile-time exhaustiveness — adding a new payment kind surfaces a
 *         compiler error in every adapter switch, not a silent default branch.</li>
 *     <li>Each variant carries exactly the payload its handler needs, so
 *         {@code newPackageId} can't accidentally be null for a
 *         {@code TeamEntryPaid}.</li>
 * </ul>
 */
public sealed interface RegistrationFulfillment {

    /** The registration this intent targets. */
    long registrationId();

    /**
     * A team-entry checkout has completed successfully. The adapter marks the
     * registration {@code paymentStatus=PAID, status=CONFIRMED} and increments
     * {@code paidSlots} by {@code slotsPaid} if legacy slot tracking is
     * active on the registration.
     */
    record TeamEntryPaid(long registrationId, int slotsPaid) implements RegistrationFulfillment {
    }

    /**
     * A package-upgrade checkout has completed. The adapter swaps the
     * registration's {@code selectedPackage} to {@code newPackageId}.
     */
    record PackageUpgraded(long registrationId, long newPackageId) implements RegistrationFulfillment {
    }

    /**
     * The registration's payment has been refunded (full refund). The adapter
     * marks {@code paymentStatus=REFUNDED}.
     */
    record Refunded(long registrationId) implements RegistrationFulfillment {
    }
}
