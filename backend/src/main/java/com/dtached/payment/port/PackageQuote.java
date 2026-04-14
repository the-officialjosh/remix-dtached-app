package com.dtached.payment.port;

/**
 * Quote returned by {@link EventGateway#quotePackage} — the delta the user must
 * pay to upgrade an existing registration to a new package.
 *
 * <p>Encapsulates the "new - current" math so the checkout service never pulls
 * a BigDecimal subtraction back into the Payment module. The adapter applies
 * the same BigDecimal-to-cents rounding policy as {@link PackageSnapshot}.</p>
 *
 * @param currentPackageId  id of the package currently on the registration
 * @param newPackageId      id of the package the user is upgrading to
 * @param differenceCents   positive delta in cents (adapter throws if non-positive)
 * @param description       human-readable "Upgrade: A -> B" line for Stripe
 */
public record PackageQuote(
        long currentPackageId,
        long newPackageId,
        long differenceCents,
        String description
) {
}
