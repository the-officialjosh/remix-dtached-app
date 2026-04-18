package com.dtached.event.port;

/**
 * Flat snapshot of an {@code EventPackage} at checkout time, exposed by the
 * event read port so the Payment module never pulls a JPA entity across the
 * boundary.
 *
 * <p>Intentionally denormalized — no JPA, no {@code BigDecimal}, no Event
 * entity traversal. Prices are carried in <strong>cents</strong> (the Stripe
 * native unit) so the checkout layer never rounds a decimal.</p>
 *
 * @param packageId  the underlying {@code EventPackage.id}
 * @param name       customer-facing package name
 * @param scope      {@code "TEAM"} or {@code "PLAYER"} — see {@code EventPackage.scope}
 * @param priceCents price in cents (exact integer; no rounding drift)
 */
public record PackageSnapshot(
        long packageId,
        String name,
        String scope,
        long priceCents
) {
}
