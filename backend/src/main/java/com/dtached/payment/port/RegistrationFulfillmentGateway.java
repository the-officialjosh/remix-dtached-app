package com.dtached.payment.port;

/**
 * Payment-owned write-side port into the Event bounded context.
 *
 * <p>Applies a sealed {@link RegistrationFulfillment} intent to the underlying
 * {@code EventRegistration} row. The adapter owns the pattern-matching
 * dispatch and transaction; the Payment module just constructs and hands off
 * the intent.</p>
 *
 * <p><strong>Dependency direction:</strong> Payment defines, Event implements.
 * Enforced by ArchUnit — see {@code PaymentEventAclTest}.</p>
 */
public interface RegistrationFulfillmentGateway {

    /**
     * Apply a fulfillment intent to the targeted registration.
     *
     * <p>Implementations MUST be transactional (the adapter uses
     * {@code @Transactional}) so the state mutation and any side effects
     * commit atomically.</p>
     *
     * @param intent a sealed {@link RegistrationFulfillment} variant
     * @throws java.util.NoSuchElementException if the registration does not exist
     */
    void apply(RegistrationFulfillment intent);
}
