package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.port.CheckoutContext;
import com.dtached.event.port.EventQueryPort;
import com.dtached.event.port.PackageQuote;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.team.infrastructure.repository.TeamRepository;
import com.dtached.auth.application.service.UserService;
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
 * in {@link EventQueryPort#quotePackage}. settle() routes a
 * {@link RegistrationFulfillment.PackageUpgraded} intent through the
 * fulfillment gateway.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PackageUpgradeCheckoutStrategy
        implements CheckoutStrategy<CheckoutIntent.PackageUpgrade> {

    private final UserService userService;
    private final EventQueryPort eventQueryPort;
    private final RegistrationFulfillmentGateway fulfillmentGateway;
    private final StripeSessionGateway stripe;
    private final TeamRepository teamRepository;

    @Override
    public Class<CheckoutIntent.PackageUpgrade> intentType() {
        return CheckoutIntent.PackageUpgrade.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.PackageUpgrade intent) {
        User user = userService.findByEmail(intent.actorEmail());

        CheckoutContext ctx = eventQueryPort.loadCheckoutContext(
                intent.eventRegistrationId(), user.getId());

        if (ctx.teamId() != intent.teamId()) {
            throw new IllegalArgumentException(
                    "Registration does not belong to this team");
        }
        if (!eventQueryPort.isTeamAuthorized(user.getId(), ctx.teamId())) {
            throw new AccessDeniedException(
                    "You are not authorized to manage this team");
        }

        // Validates: current pkg exists, new pkg exists, TEAM scope, same
        // event, positive difference.
        PackageQuote quote = eventQueryPort.quotePackage(intent.newPackageId(),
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

        Team team = teamRepository.findById(ctx.teamId())
                .orElseThrow(() -> new IllegalStateException(
                        "Team not found: " + ctx.teamId()));

        Payment draft = Payment.builder()
                .user(user)
                .team(team)
                .amountCents((int) quote.differenceCents())
                .currency(ctx.currency())
                .status("PENDING")
                .paymentType("PACKAGE_UPGRADE")
                .description(description)
                .eventRegistrationId(intent.eventRegistrationId())
                .newPackageId(intent.newPackageId())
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

        // Prefer the value persisted on the Payment row at checkout time.
        // Fall back to Stripe session metadata for legacy rows that pre-date
        // the newPackageId column (issue #380).
        Long newPkgId = payment.getNewPackageId();
        if (newPkgId == null) {
            String newPkgIdStr = stripeMetadata != null ? stripeMetadata.get("new_package_id") : null;
            if (newPkgIdStr == null) {
                log.warn("No new_package_id on payment {} row or session metadata; skipping upgrade",
                        payment.getId());
                return;
            }
            try {
                newPkgId = Long.parseLong(newPkgIdStr);
            } catch (NumberFormatException e) {
                log.error("Invalid new_package_id '{}' in metadata for payment {}", newPkgIdStr, payment.getId());
                return;
            }
        }

        try {
            fulfillmentGateway.apply(new RegistrationFulfillment.PackageUpgraded(
                    payment.getEventRegistrationId(), newPkgId));
            log.info("Registration {} upgrade intent dispatched (new package id {})",
                    payment.getEventRegistrationId(), newPkgId);
        } catch (java.util.NoSuchElementException ex) {
            log.error("PACKAGE_UPGRADE payment {} references missing registration {}",
                    payment.getId(), payment.getEventRegistrationId());
        }
    }
}
