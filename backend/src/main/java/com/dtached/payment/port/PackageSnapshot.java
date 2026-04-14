package com.dtached.payment.port;

/**
 * Flat, Payment-owned snapshot of an {@code EventPackage} at checkout time.
 *
 * <p>Intentionally denormalized — no JPA, no {@code BigDecimal}, no Event
 * entity traversal. Prices are carried in <strong>cents</strong> (the Stripe
 * native unit) so the checkout layer never rounds a decimal.</p>
 *
 * <p>Only the fields that checkout / upgrade flows actually read are included;
 * the adapter absorbs any additional Event-side columns.</p>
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
