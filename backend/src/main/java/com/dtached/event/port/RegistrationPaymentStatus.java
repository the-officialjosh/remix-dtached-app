package com.dtached.event.port;

/**
 * Projection of a registration's lifecycle payment state, exposed by the
 * event read port so Payment never has to know what string values the Event
 * module persists.
 *
 * <p>The adapter does the {@code valueOf} translation on the way out.</p>
 */
public enum RegistrationPaymentStatus {
    UNPAID,
    PAID,
    REFUNDED
}
