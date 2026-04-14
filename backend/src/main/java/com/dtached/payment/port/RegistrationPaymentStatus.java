package com.dtached.payment.port;

/**
 * Payment-owned projection of a registration's lifecycle payment state.
 *
 * <p>Kept as a small enum (not a string column reference) so Payment never has to
 * know what string values the Event module persists. The adapter does the
 * {@code valueOf} translation on the way out.</p>
 *
 * <p>RFC C1 — this type is part of the Payment bounded context and MUST NOT
 * import anything from {@code com.dtached.event..} or the Event JPA models.</p>
 */
public enum RegistrationPaymentStatus {
    UNPAID,
    PAID,
    REFUNDED
}
