package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.team.domain.entity.Team;
import com.dtached.auth.domain.entity.User;
import com.dtached.event.port.CheckoutContext;
import com.dtached.event.port.EventQueryPort;
import com.dtached.event.port.PackageSnapshot;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.event.port.RegistrationPaymentStatus;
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
 * {@link CheckoutStrategy} for {@link CheckoutIntent.TeamEntry} — coach paying
 * a team's tournament entry via the selected package.
 *
 * <p>Migrated 1:1 from {@code PaymentService.createTeamEntryCheckout}: same
 * guard chain (teamId match, authorization, not-already-paid,
 * registration-open, package-selected, positive price), same Stripe line-item
 * shape, same metadata.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TeamEntryCheckoutStrategy implements CheckoutStrategy<CheckoutIntent.TeamEntry> {

    private final UserService userService;
    private final EventQueryPort eventQueryPort;
    private final RegistrationFulfillmentGateway fulfillmentGateway;
    private final StripeSessionGateway stripe;
    private final TeamRepository teamRepository;

    @Override
    public Class<CheckoutIntent.TeamEntry> intentType() {
        return CheckoutIntent.TeamEntry.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.TeamEntry intent) {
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
        if (ctx.paymentStatus() == RegistrationPaymentStatus.PAID) {
            throw new IllegalStateException("This registration is already paid.");
        }
        if (!ctx.registrationOpen()) {
            throw new IllegalStateException("Registration is closed for this event.");
        }

        PackageSnapshot pkg = ctx.selectedPackage();
        if (pkg == null) {
            throw new IllegalStateException(
                    "No package selected for this registration. Please select a package first.");
        }
        if (pkg.priceCents() <= 0) {
            throw new IllegalStateException("Selected package has no valid price.");
        }

        String description = pkg.name() + " — " + ctx.eventName() + " — " + ctx.teamName();

        SessionCreateParams params = stripe.baseBuilder(intent.actorEmail())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(ctx.currency().toLowerCase())
                                .setUnitAmount(pkg.priceCents())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(ctx.eventName() + " — Team Entry")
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
                .amountCents((int) pkg.priceCents())
                .currency(ctx.currency())
                .status("PENDING")
                .paymentType("TEAM_ENTRY")
                .description(description)
                .eventRegistrationId(intent.eventRegistrationId())
                .build();

        return new ResolvedCheckout(params, List.of(draft), pkg.priceCents(), ctx.currency());
    }

    @Override
    public void settle(Payment payment, String stripeSessionId, Map<String, String> stripeMetadata) {
        if (payment.getEventRegistrationId() == null) {
            log.warn("TeamEntry settle called on payment {} with no registration id", payment.getId());
            return;
        }
        try {
            fulfillmentGateway.apply(new RegistrationFulfillment.TeamEntryPaid(
                    payment.getEventRegistrationId(),
                    parsePaidSlots(payment)));
        } catch (java.util.NoSuchElementException ex) {
            log.error("CRITICAL: Payment {} fulfilled but registration {} not found!",
                    payment.getId(), payment.getEventRegistrationId());
        }
    }

    /**
     * Extract the slot count from the legacy {@code "N slot(s) — ..."}
     * description prefix. Defaults to 1 for flat-pricing rows with no such
     * prefix.
     */
    private int parsePaidSlots(Payment payment) {
        try {
            String desc = payment.getDescription();
            if (desc != null && desc.contains(" slot")) {
                return Integer.parseInt(desc.split(" ")[0]);
            }
        } catch (Exception ignored) {
            // Fall through to the default below.
        }
        return 1;
    }
}
