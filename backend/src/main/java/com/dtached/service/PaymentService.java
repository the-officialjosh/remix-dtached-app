package com.dtached.service;

import com.dtached.model.Payment;
import com.dtached.model.Player;
import com.dtached.model.PricingTier;
import com.dtached.model.User;
import com.dtached.payment.port.CheckoutContext;
import com.dtached.payment.port.EventGateway;
import com.dtached.payment.port.PackageQuote;
import com.dtached.payment.port.PackageSnapshot;
import com.dtached.payment.port.RegistrationPaymentStatus;
import com.dtached.repository.PaymentRepository;
import com.dtached.repository.PlayerRepository;
import com.dtached.repository.PricingTierRepository;
import com.dtached.repository.UserRepository;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.param.checkout.SessionCreateParams;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Creates Stripe checkout sessions and records the corresponding {@link Payment}
 * rows.
 *
 * <p>Event-side data (registrations, packages, team ownership) is accessed
 * exclusively through {@link EventGateway} — enforced by ArchUnit. Payment
 * never imports {@code EventRegistration}, {@code EventPackage}, or
 * {@code TournamentEvent}. See RFC C1 (#330).</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PricingTierRepository pricingTierRepository;
    private final PlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final EventGateway eventGateway;
    private final AuditService auditService;

    @Value("${stripe.secret-key:sk_test_placeholder}")
    private String stripeSecretKey;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    @PostConstruct
    public void init() {
        Stripe.apiKey = stripeSecretKey;
    }

    public boolean isStripeConfigured() {
        return stripeSecretKey != null
                && !stripeSecretKey.isBlank()
                && !stripeSecretKey.contains("placeholder");
    }

    /**
     * Create a Stripe Checkout Session for a Player Card purchase.
     */
    @Transactional
    public Map<String, String> createPlayerCardCheckout(String email) throws StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments are not yet available. Please try again later.");
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));

        if (Boolean.TRUE.equals(player.getIsVerified())) {
            throw new IllegalStateException("Player is already verified");
        }

        PricingTier tier = pricingTierRepository.findByName("PLAYER_CARD")
                .orElseThrow(() -> new RuntimeException("PLAYER_CARD tier not found"));

        SessionCreateParams params = baseSessionBuilder(email)
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(tier.getCurrency().toLowerCase())
                                .setUnitAmount((long) tier.getPriceCents())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Dtached Player Card")
                                        .setDescription("Verified player status + digital player card")
                                        .build())
                                .build())
                        .build())
                .putMetadata("payment_type", "PLAYER_CARD")
                .putMetadata("user_id", user.getId().toString())
                .putMetadata("player_id", player.getId().toString())
                .build();

        Payment payment = Payment.builder()
                .userId(user.getId())
                .playerId(player.getId())
                .pricingTier(tier)
                .amountCents(tier.getPriceCents())
                .currency(tier.getCurrency())
                .status("PENDING")
                .paymentType("PLAYER_CARD")
                .description("Player Card — " + player.getFirstName() + " " + player.getLastName())
                .build();

        return executeCheckout(params, payment);
    }

    /**
     * Create a Stripe Checkout Session for a Player Card, paid by team coach/manager.
     */
    @Transactional
    public Map<String, String> createPlayerCardCheckoutByCoach(String coachEmail, Long playerId) throws StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments are not yet available. Please try again later.");
        }
        User coach = userRepository.findByEmail(coachEmail)
                .orElseThrow(() -> new RuntimeException("Coach not found"));

        Player player = playerRepository.findById(playerId)
                .orElseThrow(() -> new RuntimeException("Player not found"));

        if (Boolean.TRUE.equals(player.getIsVerified())) {
            throw new IllegalStateException("Player is already verified");
        }

        if (player.getTeam() == null) {
            throw new IllegalStateException("Player is not on a team");
        }

        Long teamId = player.getTeam().getId();
        if (!eventGateway.isTeamAuthorized(coach.getId(), teamId)) {
            throw new AccessDeniedException("You are not authorized to manage this team");
        }

        PricingTier tier = pricingTierRepository.findByName("PLAYER_CARD")
                .orElseThrow(() -> new RuntimeException("PLAYER_CARD tier not found"));

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(coachEmail)
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(tier.getCurrency().toLowerCase())
                                .setUnitAmount((long) tier.getPriceCents())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Dtached Player Card — " + player.getFirstName() + " " + player.getLastName())
                                        .setDescription("Verified player status paid by team")
                                        .build())
                                .build())
                        .build())
                .putMetadata("payment_type", "PLAYER_CARD")
                .putMetadata("user_id", coach.getId().toString())
                .putMetadata("player_id", player.getId().toString())
                .putMetadata("paid_by", "TEAM")
                .build();

        Session session = Session.create(params);

        Payment payment = Payment.builder()
                .userId(coach.getId())
                .playerId(player.getId())
                .teamId(teamId)
                .pricingTier(tier)
                .stripeSessionId(session.getId())
                .amountCents(tier.getPriceCents())
                .currency(tier.getCurrency())
                .status("PENDING")
                .paymentType("PLAYER_CARD")
                .description("Player Card — " + player.getFirstName() + " " + player.getLastName() + " (Paid by team)")
                .build();
        paymentRepository.save(payment);

        return Map.of("sessionId", session.getId(), "url", session.getUrl());
    }

    /**
     * Create a Stripe Checkout Session for a Team Tournament Entry.
     * Uses the selected EventPackage for pricing (via {@link EventGateway}).
     */
    @Transactional
    public Map<String, String> createTeamEntryCheckout(String email, Long teamId, Long eventRegistrationId) throws StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments are not yet available. Please try again later.");
        }
        if (eventRegistrationId == null) {
            throw new IllegalArgumentException("eventRegistrationId is required for team entry checkout.");
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        CheckoutContext ctx = eventGateway.loadCheckoutContext(eventRegistrationId, user.getId());

        if (teamId == null || ctx.teamId() != teamId.longValue()) {
            // The URL-bound teamId must match the registration's team
            throw new IllegalArgumentException("Registration does not belong to this team");
        }
        if (!eventGateway.isTeamAuthorized(user.getId(), ctx.teamId())) {
            throw new AccessDeniedException("You are not authorized to manage this team");
        }
        if (ctx.paymentStatus() == RegistrationPaymentStatus.PAID) {
            throw new IllegalStateException("This registration is already paid.");
        }
        if (!ctx.registrationOpen()) {
            throw new IllegalStateException("Registration is closed for this event.");
        }

        PackageSnapshot pkg = ctx.selectedPackage();
        if (pkg == null) {
            throw new IllegalStateException("No package selected for this registration. Please select a package first.");
        }
        if (pkg.priceCents() <= 0) {
            throw new IllegalStateException("Selected package has no valid price.");
        }

        String description = pkg.name() + " — " + ctx.eventName() + " — " + ctx.teamName();

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(email)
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
                .putMetadata("payment_type", "TEAM_ENTRY")
                .putMetadata("user_id", user.getId().toString())
                .putMetadata("team_id", String.valueOf(ctx.teamId()))
                .putMetadata("event_registration_id", eventRegistrationId.toString())
                .build();

        Session session = Session.create(params);

        Payment payment = Payment.builder()
                .userId(user.getId())
                .teamId(ctx.teamId())
                .stripeSessionId(session.getId())
                .amountCents((int) pkg.priceCents())
                .currency(ctx.currency())
                .status("PENDING")
                .paymentType("TEAM_ENTRY")
                .description(description)
                .eventRegistrationId(eventRegistrationId)
                .build();
        paymentRepository.save(payment);

        return Map.of("sessionId", session.getId(), "url", session.getUrl());
    }

    /**
     * Upgrade a team registration to a higher-priced package (e.g., basic → with uniforms).
     * Charges the price difference between the current and new package.
     */
    @Transactional
    public Map<String, String> createPackageUpgradeCheckout(String email, Long teamId, Long eventRegistrationId, Long newPackageId) throws StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments are not yet available. Please try again later.");
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        CheckoutContext ctx = eventGateway.loadCheckoutContext(eventRegistrationId, user.getId());

        if (teamId == null || ctx.teamId() != teamId.longValue()) {
            throw new IllegalArgumentException("Registration does not belong to this team");
        }
        if (!eventGateway.isTeamAuthorized(user.getId(), ctx.teamId())) {
            throw new AccessDeniedException("You are not authorized to manage this team");
        }

        // quote handles: current pkg exists, new pkg exists, TEAM scope, same event, positive diff
        PackageQuote quote = eventGateway.quotePackage(newPackageId, eventRegistrationId);

        String description = quote.description() + " — " + ctx.teamName();

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(email)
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
                .putMetadata("payment_type", "PACKAGE_UPGRADE")
                .putMetadata("user_id", user.getId().toString())
                .putMetadata("team_id", String.valueOf(ctx.teamId()))
                .putMetadata("event_registration_id", eventRegistrationId.toString())
                .putMetadata("new_package_id", newPackageId.toString())
                .build();

        Session session = Session.create(params);

        Payment payment = Payment.builder()
                .userId(user.getId())
                .teamId(ctx.teamId())
                .stripeSessionId(session.getId())
                .amountCents((int) quote.differenceCents())
                .currency(ctx.currency())
                .status("PENDING")
                .paymentType("PACKAGE_UPGRADE")
                .description(description)
                .eventRegistrationId(eventRegistrationId)
                .build();
        paymentRepository.save(payment);

        return Map.of("sessionId", session.getId(), "url", session.getUrl());
    }

    /**
     * @deprecated Player event payments are no longer supported. Event fees are managed at the team level.
     */
    @Transactional
    public Map<String, String> createPlayerEventCheckout(String email, Long eventRegistrationId) throws StripeException {
        throw new UnsupportedOperationException(
                "Individual player event payments are no longer supported. Event fees are managed at the team level.");

    }

    /**
     * Create a Stripe Checkout Session for a coach paying for multiple items at once.
     * Supports: player card(s) + event entry slot(s) in a single Stripe session.
     */
    @Transactional
    public Map<String, String> createBulkCoachCheckout(
            String coachEmail,
            List<Long> playerCardPlayerIds,
            List<Map<String, Object>> eventEntries
    ) throws StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments are not yet available. Please try again later.");
        }
        User coach = userRepository.findByEmail(coachEmail)
                .orElseThrow(() -> new RuntimeException("Coach not found"));

        SessionCreateParams.Builder builder = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(coachEmail)
                .putMetadata("payment_type", "COACH_BULK")
                .putMetadata("user_id", coach.getId().toString());

        int totalCents = 0;
        StringBuilder descParts = new StringBuilder();

        // --- Player Card Line Items ---
        if (playerCardPlayerIds != null && !playerCardPlayerIds.isEmpty()) {
            PricingTier tier = pricingTierRepository.findByName("PLAYER_CARD")
                    .orElseThrow(() -> new RuntimeException("PLAYER_CARD tier not found"));

            for (Long playerId : playerCardPlayerIds) {
                Player player = playerRepository.findById(playerId)
                        .orElseThrow(() -> new RuntimeException("Player not found: " + playerId));

                if (Boolean.TRUE.equals(player.getIsVerified())) continue;
                if (player.getTeam() == null) {
                    throw new IllegalStateException("Player is not on a team");
                }

                Long playerTeamId = player.getTeam().getId();
                if (!eventGateway.isTeamAuthorized(coach.getId(), playerTeamId)) {
                    throw new AccessDeniedException("You are not authorized to manage team " + playerTeamId);
                }

                builder.addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(tier.getCurrency().toLowerCase())
                                .setUnitAmount((long) tier.getPriceCents())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Player Card — " + player.getFirstName() + " " + player.getLastName())
                                        .setDescription("Verified player status")
                                        .build())
                                .build())
                        .build());

                totalCents += tier.getPriceCents();

                // Save individual payment record
                paymentRepository.save(Payment.builder()
                        .userId(coach.getId())
                        .playerId(playerId)
                        .teamId(playerTeamId)
                        .pricingTier(tier)
                        .amountCents(tier.getPriceCents())
                        .currency(tier.getCurrency())
                        .status("PENDING_BULK")
                        .paymentType("PLAYER_CARD")
                        .description("Player Card — " + player.getFirstName() + " " + player.getLastName() + " (Paid by team)")
                        .build());

                if (descParts.length() > 0) descParts.append(", ");
                descParts.append("Card: ").append(player.getFirstName());
            }
        }

        // --- Event Entry Line Items ---
        if (eventEntries != null && !eventEntries.isEmpty()) {
            for (Map<String, Object> entry : eventEntries) {
                Long regId = ((Number) entry.get("eventRegistrationId")).longValue();

                CheckoutContext entryCtx = eventGateway.loadCheckoutContext(regId, coach.getId());
                if (!eventGateway.isTeamAuthorized(coach.getId(), entryCtx.teamId())) {
                    throw new AccessDeniedException("You are not authorized to manage team " + entryCtx.teamId());
                }

                if (entryCtx.paymentStatus() == RegistrationPaymentStatus.PAID) continue;

                PackageSnapshot pkg = entryCtx.selectedPackage();
                if (pkg == null) {
                    throw new IllegalStateException("Event registration requires a package selection. No entryFee fallback.");
                }
                long lineTotal = pkg.priceCents();
                String lineDesc = pkg.name() + " — " + entryCtx.eventName() + " — " + entryCtx.teamName();

                builder.addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(entryCtx.currency().toLowerCase())
                                .setUnitAmount(lineTotal)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(entryCtx.eventName() + " — Team Entry")
                                        .setDescription(lineDesc)
                                        .build())
                                .build())
                        .build());

                totalCents += (int) lineTotal;

                paymentRepository.save(Payment.builder()
                        .userId(coach.getId())
                        .teamId(entryCtx.teamId())
                        .amountCents((int) lineTotal)
                        .currency(entryCtx.currency())
                        .status("PENDING_BULK")
                        .paymentType("TEAM_ENTRY")
                        .description(lineDesc)
                        .eventRegistrationId(regId)
                        .build());

                if (descParts.length() > 0) descParts.append(", ");
                descParts.append(entryCtx.eventName()).append(": ").append(lineDesc);
            }
        }

        if (totalCents == 0) {
            throw new IllegalStateException("No items to pay for. All selected items may already be paid.");
        }

        Session session = Session.create(builder.build());

        // Store the bulk session ID on all PENDING_BULK payments so webhook can find them
        List<Payment> bulkPayments = paymentRepository.findByUserIdAndStatus(coach.getId(), "PENDING_BULK");
        for (Payment p : bulkPayments) {
            p.setStripeSessionId(session.getId());
            p.setStatus("PENDING");
            paymentRepository.save(p);
        }

        log.info("BULK CHECKOUT created: {} items, total {}c — {}", bulkPayments.size(), totalCents, descParts);

        return Map.of("sessionId", session.getId(), "url", session.getUrl());
    }

    /**
     * Refund a completed payment via Stripe (admin only).
     * @param amountCents if provided, issues a partial refund for that amount; otherwise full refund.
     */
    @Transactional
    public Map<String, String> refundPayment(Long paymentId, String adminEmail, Long amountCents) throws com.stripe.exception.StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments not configured");
        }
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new RuntimeException("Payment not found"));
        if (!"COMPLETED".equals(payment.getStatus())) {
            throw new IllegalStateException("Only completed payments can be refunded");
        }
        if (payment.getStripePaymentIntentId() == null || payment.getStripePaymentIntentId().isBlank()) {
            throw new IllegalStateException("No Stripe payment intent found for this payment");
        }
        if (amountCents != null && amountCents > payment.getAmountCents()) {
            throw new IllegalStateException("Refund amount exceeds payment amount");
        }

        var paramsBuilder = com.stripe.param.RefundCreateParams.builder()
                .setPaymentIntent(payment.getStripePaymentIntentId());
        if (amountCents != null) {
            paramsBuilder.setAmount(amountCents);
        }
        com.stripe.model.Refund refund = com.stripe.model.Refund.create(paramsBuilder.build());

        boolean isPartial = amountCents != null && amountCents < payment.getAmountCents();
        payment.setStatus(isPartial ? "PARTIALLY_REFUNDED" : "REFUNDED");
        paymentRepository.save(payment);

        long refundedAmount = amountCents != null ? amountCents : payment.getAmountCents();
        log.info("Payment {} {}refunded ({}c) by admin {} — Stripe refund: {}",
                paymentId, isPartial ? "partially " : "", refundedAmount, adminEmail, refund.getId());

        // Audit trail for refund actions
        auditService.logAction("PAYMENTS", paymentId, isPartial ? "PARTIAL_REFUND" : "REFUND", null, null,
                "Admin " + adminEmail + " refunded " + refundedAmount + "c — Stripe ID: " + refund.getId());

        return Map.of(
                "message", isPartial ? "Partial refund issued" : "Payment refunded successfully",
                "refundId", refund.getId(),
                "amount", String.valueOf(refundedAmount)
        );
    }

    /**
     * Shared helper: create Stripe session + save payment record.
     * Reduces duplication across checkout methods.
     */
    private Map<String, String> executeCheckout(SessionCreateParams params, Payment payment) throws StripeException {
        Session session = Session.create(params);
        payment.setStripeSessionId(session.getId());
        paymentRepository.save(payment);
        return Map.of("sessionId", session.getId(), "url", session.getUrl());
    }

    /**
     * Build standard Stripe session params with automatic tax and standard success/cancel URLs.
     */
    private SessionCreateParams.Builder baseSessionBuilder(String customerEmail) {
        return SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(customerEmail);
    }
}
