package com.dtached.payment.checkout;

import com.dtached.model.Payment;
import com.dtached.model.User;
import com.dtached.payment.port.CheckoutContext;
import com.dtached.payment.port.EventGateway;
import com.dtached.payment.port.PackageQuote;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.repository.UserRepository;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * {@link CheckoutStrategy} for {@link CheckoutIntent.PackageUpgrade} —
 * coach upgrades a team registration to a higher-priced package, paying the
 * difference.
 *
 * <p>Migrated from {@code PaymentService.createPackageUpgradeCheckout}. All
 * quote math (new-vs-current, positive delta, scope check, same event) lives
 * in {@link EventGateway#quotePackage}. settle() routes a
 * {@link RegistrationFulfillment.PackageUpgraded} intent through the
 * fulfillment gateway.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PackageUpgradeCheckoutStrategy
        implements CheckoutStrategy<CheckoutIntent.PackageUpgrade> {

    private final UserRepository userRepository;
    private final EventGateway eventGateway;
    private final RegistrationFulfillmentGateway fulfillmentGateway;
    private final StripeSessionGateway stripe;

    @Override
    public Class<CheckoutIntent.PackageUpgrade> intentType() {
        return CheckoutIntent.PackageUpgrade.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.PackageUpgrade intent) {
        User user = userRepository.findByEmail(intent.actorEmail())
                .orElseThrow(() -> new RuntimeException("User not found"));

        CheckoutContext ctx = eventGateway.loadCheckoutContext(
                intent.eventRegistrationId(), user.getId());

        if (ctx.teamId() != intent.teamId()) {
            throw new IllegalArgumentException(
                    "Registration does not belong to this team");
        }
        if (!eventGateway.isTeamAuthorized(user.getId(), ctx.teamId())) {
            throw new AccessDeniedException(
                    "You are not authorized to manage this team");
        }

        // Validates: current pkg exists, new pkg exists, TEAM scope, same
        // event, positive difference.
        PackageQuote quote = eventGateway.quotePackage(intent.newPackageId(),
                intent.eventRegistrationId());

        String description = quote.description() + " — " + ctx.teamName();

        SessionCreateParams params = stripe.baseBuilder(intent.actorEmail())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(ctx.currency().toLowerCase())
                                .setUnitAmount(quote.differenceCents())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Package Upgrade — " + ctx.eventName())
                                        .setDescription(description)
                                        .build())
                                .build())
                        .build())
                .putAllMetadata(IntentEnvelope.encode(intent, user.getId()))
                .build();

        Payment draft = Payment.builder()
                .userId(user.getId())
                .teamId(ctx.teamId())
                .amountCents((int) quote.differenceCents())
                .currency(ctx.currency())
                .status("PENDING")
                .paymentType("PACKAGE_UPGRADE")
                .description(description)
                .eventRegistrationId(intent.eventRegistrationId())
                .build();

        return new ResolvedCheckout(params, List.of(draft),
                quote.differenceCents(), ctx.currency());
    }

    @Override
    public void settle(Payment payment, String stripeSessionId, Map<String, String> stripeMetadata) {
        if (payment.getEventRegistrationId() == null) {
            log.warn("PackageUpgrade settle called on payment {} with no registration id", payment.getId());
            return;
        }

        String newPkgIdStr = stripeMetadata != null ? stripeMetadata.get("new_package_id") : null;
        if (newPkgIdStr == null) {
            log.warn("No new_package_id in session metadata for PACKAGE_UPGRADE payment {}; skipping upgrade",
                    payment.getId());
            return;
        }

        try {
            long newPkgId = Long.parseLong(newPkgIdStr);
            fulfillmentGateway.apply(new RegistrationFulfillment.PackageUpgraded(
                    payment.getEventRegistrationId(), newPkgId));
            log.info("Registration {} upgrade intent dispatched (new package id {})",
                    payment.getEventRegistrationId(), newPkgId);
        } catch (NumberFormatException e) {
            log.error("Invalid new_package_id '{}' in metadata for payment {}", newPkgIdStr, payment.getId());
        } catch (java.util.NoSuchElementException ex) {
            log.error("PACKAGE_UPGRADE payment {} references missing registration {}",
                    payment.getId(), payment.getEventRegistrationId());
        }
    }
}
