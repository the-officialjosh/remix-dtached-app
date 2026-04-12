package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.UserRole;
import com.dtached.dtached.repository.*;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Charge;
import com.stripe.model.Dispute;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PricingTierRepository pricingTierRepository;
    private final PlayerRepository playerRepository;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final TeamStaffRepository teamStaffRepository;
    private final EventRegistrationRepository registrationRepository;
    private final EventRegistrationPlayerRepository eventRegistrationPlayerRepository;
    private final com.dtached.dtached.repository.EventPackageRepository packageRepository;
    private final AuditService auditService;

    @Value("${stripe.secret-key:sk_test_placeholder}")
    private String stripeSecretKey;

    @Value("${stripe.webhook-secret:whsec_placeholder}")
    private String webhookSecret;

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

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(email)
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

        Session session = Session.create(params);

        // Save payment record
        Payment payment = Payment.builder()
                .userId(user.getId())
                .playerId(player.getId())
                .pricingTier(tier)
                .stripeSessionId(session.getId())
                .amountCents(tier.getPriceCents())
                .currency(tier.getCurrency())
                .status("PENDING")
                .paymentType("PLAYER_CARD")
                .description("Player Card — " + player.getFirstName() + " " + player.getLastName())
                .build();
        paymentRepository.save(payment);

        return Map.of("sessionId", session.getId(), "url", session.getUrl());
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

        requireManagedTeam(coach, player.getTeam().getId());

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
                .teamId(player.getTeam().getId())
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
     * Uses the event's own entryFee (per-event pricing, not global tier).
     */
    @Transactional
    public Map<String, String> createTeamEntryCheckout(String email, Long teamId, Long eventRegistrationId) throws StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments are not yet available. Please try again later.");
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (eventRegistrationId == null) {
            throw new IllegalArgumentException("eventRegistrationId is required for team entry checkout.");
        }

        Team team = requireManagedTeam(user, teamId);
        EventRegistration registration = requireManagedRegistration(user, teamId, eventRegistrationId);

        if ("PAID".equals(registration.getPaymentStatus())) {
            throw new IllegalStateException("This registration is already paid.");
        }

        // Use flat package price if available, fall back to legacy entryFee * slots
        long totalCents;
        String description;
        TournamentEvent event = registration.getEvent();

        if (registration.getSelectedPackage() != null) {
            // New flat team pricing
            java.math.BigDecimal packagePrice = registration.getSelectedPackage().getPrice();
            if (packagePrice == null || packagePrice.compareTo(java.math.BigDecimal.ZERO) <= 0) {
                throw new IllegalStateException("Selected package has no valid price.");
            }
            totalCents = packagePrice.multiply(java.math.BigDecimal.valueOf(100)).longValue();
            description = registration.getSelectedPackage().getName() + " — " + event.getName() + " — " + team.getName();
        } else {
            // Legacy per-slot pricing (backward compatibility)
            if (event.getEntryFee() == null || event.getEntryFee().compareTo(java.math.BigDecimal.ZERO) <= 0) {
                throw new IllegalStateException("This event has no entry fee configured.");
            }
            long unitPriceCents = event.getEntryFee().multiply(java.math.BigDecimal.valueOf(100)).longValue();
            int unpaid = registration.getPurchasedSlots() - registration.getPaidSlots();
            if (unpaid <= 0) {
                throw new IllegalStateException("All slots are already paid for this registration.");
            }
            totalCents = unitPriceCents * unpaid;
            description = unpaid + " slot(s) — " + event.getName() + " — " + team.getName();
        }

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(email)
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("cad")
                                .setUnitAmount(totalCents)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(event.getName() + " — Team Entry")
                                        .setDescription(description)
                                        .build())
                                .build())
                        .build())
                .putMetadata("payment_type", "TEAM_ENTRY")
                .putMetadata("user_id", user.getId().toString())
                .putMetadata("team_id", team.getId().toString())
                .putMetadata("event_registration_id", eventRegistrationId.toString())
                .build();

        Session session = Session.create(params);

        Payment payment = Payment.builder()
                .userId(user.getId())
                .teamId(teamId)
                .stripeSessionId(session.getId())
                .amountCents((int) totalCents)
                .currency("CAD")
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

        Team team = requireManagedTeam(user, teamId);
        EventRegistration registration = requireManagedRegistration(user, teamId, eventRegistrationId);

        EventPackage currentPkg = registration.getSelectedPackage();
        if (currentPkg == null) {
            throw new IllegalStateException("Registration has no package selected.");
        }

        EventPackage newPkg = packageRepository.findById(newPackageId)
                .orElseThrow(() -> new RuntimeException("Package not found"));
        if (!"TEAM".equals(newPkg.getScope())) {
            throw new IllegalStateException("Target package is not a team package.");
        }
        if (!newPkg.getEvent().getId().equals(registration.getEvent().getId())) {
            throw new IllegalStateException("Target package does not belong to this event.");
        }

        java.math.BigDecimal currentPrice = currentPkg.getPrice() != null ? currentPkg.getPrice() : java.math.BigDecimal.ZERO;
        java.math.BigDecimal newPrice = newPkg.getPrice() != null ? newPkg.getPrice() : java.math.BigDecimal.ZERO;
        java.math.BigDecimal difference = newPrice.subtract(currentPrice);

        if (difference.compareTo(java.math.BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("New package is not more expensive than current package.");
        }

        long diffCents = difference.multiply(java.math.BigDecimal.valueOf(100)).longValue();
        String description = "Upgrade: " + currentPkg.getName() + " → " + newPkg.getName() + " — " + registration.getEvent().getName() + " — " + team.getName();

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(email)
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("cad")
                                .setUnitAmount(diffCents)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Package Upgrade — " + registration.getEvent().getName())
                                        .setDescription(description)
                                        .build())
                                .build())
                        .build())
                .putMetadata("payment_type", "PACKAGE_UPGRADE")
                .putMetadata("user_id", user.getId().toString())
                .putMetadata("team_id", team.getId().toString())
                .putMetadata("event_registration_id", eventRegistrationId.toString())
                .putMetadata("new_package_id", newPackageId.toString())
                .build();

        Session session = Session.create(params);

        Payment payment = Payment.builder()
                .userId(user.getId())
                .teamId(teamId)
                .stripeSessionId(session.getId())
                .amountCents((int) diffCents)
                .currency("CAD")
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

                requireManagedTeam(coach, player.getTeam().getId());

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
                        .teamId(player.getTeam() != null ? player.getTeam().getId() : null)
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

                EventRegistration reg = registrationRepository.findById(regId)
                        .orElseThrow(() -> new RuntimeException("Registration not found: " + regId));
                requireManagedTeam(coach, reg.getTeam().getId());

                if ("PAID".equals(reg.getPaymentStatus())) continue;

                TournamentEvent event = reg.getEvent();

                // Use flat package price if available, fall back to legacy slot math
                long lineTotal;
                String lineDesc;
                if (reg.getSelectedPackage() != null) {
                    lineTotal = reg.getSelectedPackage().getPrice().multiply(java.math.BigDecimal.valueOf(100)).longValue();
                    lineDesc = reg.getSelectedPackage().getName() + " — " + event.getName() + " — " + reg.getTeam().getName();
                } else {
                    if (event.getEntryFee() == null || event.getEntryFee().compareTo(java.math.BigDecimal.ZERO) <= 0) {
                        continue;
                    }
                    int slots = entry.get("slots") != null ? ((Number) entry.get("slots")).intValue() : 1;
                    int unpaid = reg.getPurchasedSlots() - reg.getPaidSlots();
                    int slotsToPay = Math.min(slots, unpaid);
                    if (slotsToPay <= 0) continue;
                    long unitPriceCents = event.getEntryFee().multiply(java.math.BigDecimal.valueOf(100)).longValue();
                    lineTotal = unitPriceCents * slotsToPay;
                    lineDesc = slotsToPay + " slot(s) — " + event.getName() + " — " + reg.getTeam().getName();
                }

                builder.addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("cad")
                                .setUnitAmount(lineTotal)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(event.getName() + " — Team Entry")
                                        .setDescription(lineDesc)
                                        .build())
                                .build())
                        .build());

                totalCents += (int) lineTotal;

                paymentRepository.save(Payment.builder()
                        .userId(coach.getId())
                        .teamId(reg.getTeam().getId())
                        .amountCents((int) lineTotal)
                        .currency("CAD")
                        .status("PENDING_BULK")
                        .paymentType("TEAM_ENTRY")
                        .description(lineDesc)
                        .eventRegistrationId(regId)
                        .build());

                if (descParts.length() > 0) descParts.append(", ");
                descParts.append(event.getName()).append(": ").append(lineDesc);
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

        log.info("✅ BULK CHECKOUT created: {} items, total {}¢ — {}", bulkPayments.size(), totalCents, descParts);

        return Map.of("sessionId", session.getId(), "url", session.getUrl());
    }

    /**
     * Handle Stripe webhook events.
     */
    @Transactional
    public void handleWebhook(String payload, String sigHeader) {
        Event event;
        try {
            event = Webhook.constructEvent(payload, sigHeader, webhookSecret);
        } catch (SignatureVerificationException e) {
            log.error("Stripe webhook signature verification failed", e);
            throw new RuntimeException("Invalid webhook signature");
        } catch (Exception e) {
            log.error("Stripe webhook parsing failed", e);
            throw new RuntimeException("Invalid webhook payload");
        }

        switch (event.getType()) {
            case "checkout.session.completed" -> {
                Session session = (Session) event.getDataObjectDeserializer()
                        .getObject().orElse(null);
                if (session != null) {
                    handleCheckoutComplete(session);
                }
            }
            case "charge.refunded" -> {
                Charge charge = (Charge) event.getDataObjectDeserializer()
                        .getObject().orElse(null);
                if (charge != null) {
                    handleChargeRefunded(charge);
                }
            }
            case "charge.dispute.created" -> {
                Dispute dispute = (Dispute) event.getDataObjectDeserializer()
                        .getObject().orElse(null);
                if (dispute != null) {
                    handleDisputeCreated(dispute);
                }
            }
            default -> log.debug("Unhandled Stripe event type: {}", event.getType());
        }
    }

    private void handleCheckoutComplete(Session session) {
        // Support both single and bulk payments per session
        List<Payment> payments = paymentRepository.findAllByStripeSessionId(session.getId());
        if (payments.isEmpty()) {
            log.warn("No payment found for session: {}", session.getId());
            return;
        }

        for (Payment payment : payments) {
            // Idempotency: skip already-fulfilled payments (e.g. Stripe webhook retry)
            if ("COMPLETED".equals(payment.getStatus())) {
                log.info("Skipping already-completed payment {} for session {}", payment.getId(), session.getId());
                continue;
            }

            payment.setStatus("COMPLETED");
            payment.setStripePaymentIntentId(session.getPaymentIntent());
            payment.setCompletedAt(LocalDateTime.now());
            paymentRepository.save(payment);

            // Fulfill based on type
            switch (payment.getPaymentType()) {
                case "PLAYER_CARD" -> fulfillPlayerCard(payment);
                case "TEAM_ENTRY", "PLAYER_EVENT_ENTRY" -> fulfillTeamEntry(payment);
                case "PACKAGE_UPGRADE" -> fulfillPackageUpgrade(payment, session.getMetadata());
                default -> log.warn("Unknown payment type: {}", payment.getPaymentType());
            }
        }

        log.info("Fulfilled {} payment(s) for session {}", payments.size(), session.getId());
    }

    private void handleChargeRefunded(Charge charge) {
        String paymentIntentId = charge.getPaymentIntent();
        if (paymentIntentId == null) {
            log.warn("charge.refunded event has no payment intent ID");
            return;
        }
        paymentRepository.findByStripePaymentIntentId(paymentIntentId).ifPresentOrElse(payment -> {
            boolean fullyRefunded = Boolean.TRUE.equals(charge.getRefunded());
            if (fullyRefunded) {
                payment.setStatus("REFUNDED");
            } else if (!"REFUNDED".equals(payment.getStatus())) {
                payment.setStatus("PARTIALLY_REFUNDED");
            }
            paymentRepository.save(payment);
            log.info("Payment {} status updated to {} via charge.refunded webhook", payment.getId(), payment.getStatus());
        }, () -> log.warn("No payment found for payment intent: {} (charge.refunded)", paymentIntentId));
    }

    private void handleDisputeCreated(Dispute dispute) {
        String paymentIntentId = dispute.getPaymentIntent();
        if (paymentIntentId == null) {
            log.warn("charge.dispute.created event has no payment intent ID");
            return;
        }
        paymentRepository.findByStripePaymentIntentId(paymentIntentId).ifPresentOrElse(payment -> {
            String previousStatus = payment.getStatus();
            payment.setStatus("DISPUTED");
            paymentRepository.save(payment);
            auditService.logAction("PAYMENT", payment.getId(), "DISPUTE_CREATED", null,
                    Map.of("previousStatus", previousStatus, "disputeId", dispute.getId(),
                            "reason", dispute.getReason() != null ? dispute.getReason() : "unknown"),
                    "Stripe dispute opened for payment #" + payment.getId() + " (PI: " + paymentIntentId + ")");
            log.warn("Payment {} marked DISPUTED — dispute: {}, reason: {}",
                    payment.getId(), dispute.getId(), dispute.getReason());
        }, () -> log.warn("No payment found for payment intent: {} (charge.dispute.created)", paymentIntentId));
    }

    private void fulfillPlayerCard(Payment payment) {
        if (payment.getPlayerId() != null) {
            playerRepository.findById(payment.getPlayerId()).ifPresent(player -> {
                player.setIsVerified(true);
                player.setStatus("FREE_AGENT");
                playerRepository.save(player);
                log.info("Player {} verified via Player Card purchase", player.getId());
            });
        }
    }

    private void fulfillTeamEntry(Payment payment) {
        if (payment.getEventRegistrationId() == null) {
            return;
        }

        registrationRepository.findById(payment.getEventRegistrationId()).ifPresentOrElse(reg -> {
            // New flat pricing: set paymentStatus directly
            reg.setPaymentStatus("PAID");
            reg.setStatus("CONFIRMED");

            // Legacy slot tracking (backward compatibility)
            if (reg.getPurchasedSlots() != null && reg.getPurchasedSlots() > 0) {
                int slotsPaid = parsePaidSlots(payment);
                reg.setPaidSlots(reg.getPaidSlots() + slotsPaid);
            }

            registrationRepository.save(reg);
            log.info("Registration {} — PAID (status=CONFIRMED, package={})",
                    reg.getId(), reg.getSelectedPackage() != null ? reg.getSelectedPackage().getName() : "legacy");
        }, () -> {
            log.error("CRITICAL: Payment {} fulfilled but registration {} not found!",
                    payment.getId(), payment.getEventRegistrationId());
        });

        // Legacy: verify covered players if PLAYER_EVENT_ENTRY
        if ("PLAYER_EVENT_ENTRY".equals(payment.getPaymentType()) && payment.getPlayerId() != null) {
            playerRepository.findById(payment.getPlayerId()).ifPresent(player -> {
                player.setIsVerified(true);
                playerRepository.save(player);
                log.info("Player {} verified via Player Event Entry purchase", player.getId());
            });
        }
    }

    private void fulfillPackageUpgrade(Payment payment, java.util.Map<String, String> sessionMetadata) {
        if (payment.getEventRegistrationId() == null) return;

        registrationRepository.findById(payment.getEventRegistrationId()).ifPresent(reg -> {
            // Use the exact package ID from Stripe session metadata (set during checkout)
            String newPkgIdStr = sessionMetadata != null ? sessionMetadata.get("new_package_id") : null;

            if (newPkgIdStr != null) {
                try {
                    Long newPkgId = Long.parseLong(newPkgIdStr);
                    packageRepository.findById(newPkgId).ifPresentOrElse(
                            newPkg -> reg.setSelectedPackage(newPkg),
                            () -> log.error("Package {} from metadata not found for payment {}", newPkgId, payment.getId())
                    );
                } catch (NumberFormatException e) {
                    log.error("Invalid new_package_id '{}' in metadata for payment {}", newPkgIdStr, payment.getId());
                }
            } else {
                log.warn("No new_package_id in session metadata for PACKAGE_UPGRADE payment {}; skipping upgrade", payment.getId());
            }

            registrationRepository.save(reg);
            log.info("Registration {} upgraded to package {} via PACKAGE_UPGRADE payment",
                    reg.getId(), reg.getSelectedPackage() != null ? reg.getSelectedPackage().getName() : "unknown");
        });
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
        log.info("Payment {} {}refunded ({}¢) by admin {} — Stripe refund: {}",
                paymentId, isPartial ? "partially " : "", refundedAmount, adminEmail, refund.getId());
        return Map.of(
                "message", isPartial ? "Partial refund issued" : "Payment refunded successfully",
                "refundId", refund.getId(),
                "amount", String.valueOf(refundedAmount)
        );
    }

    /**
     * Get all payments (admin).
     */
    public List<Payment> getAllPayments() {
        return paymentRepository.findAll();
    }

    /**
     * Get payments for a specific user.
     */
    public List<Payment> getUserPayments(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return paymentRepository.findByUserId(user.getId());
    }

    /**
     * Get pricing tiers.
     */
    @org.springframework.cache.annotation.Cacheable("paymentTiers")
    public List<PricingTier> getPricingTiers() {
        return pricingTierRepository.findAll();
    }

    /**
     * Revenue summary for admin dashboard.
     */
    public Map<String, Object> getRevenueSummary() {
        List<Payment> all = paymentRepository.findAll();
        List<Payment> completed = all.stream()
                .filter(p -> "COMPLETED".equals(p.getStatus()))
                .toList();

        long totalRevenue = completed.stream()
                .mapToLong(Payment::getAmountCents).sum();
        long playerCardCount = completed.stream()
                .filter(p -> "PLAYER_CARD".equals(p.getPaymentType())).count();
        long teamEntryCount = completed.stream()
                .filter(p -> "TEAM_ENTRY".equals(p.getPaymentType())).count();

        return Map.of(
                "totalRevenueCents", totalRevenue,
                "totalPayments", completed.size(),
                "playerCardCount", playerCardCount,
                "teamEntryCount", teamEntryCount,
                "pendingPayments", all.size() - completed.size()
        );
    }

    /**
     * Team-level payment summary.
     */
    public Map<String, Object> getTeamPaymentSummary(Long teamId) {
        teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        List<Player> teamPlayers = playerRepository.findByTeamId(teamId);

        List<Payment> teamPayments = paymentRepository.findByTeamId(teamId);
        
        long totalPaid = teamPayments.stream()
                .filter(p -> "COMPLETED".equals(p.getStatus()))
                .mapToLong(Payment::getAmountCents).sum();
                
        long totalOutstanding = teamPayments.stream()
                .filter(p -> "PENDING".equals(p.getStatus()))
                .mapToLong(Payment::getAmountCents).sum();

        List<Long> verifiedPlayerIds = teamPlayers.stream()
                .filter(player -> Boolean.TRUE.equals(player.getIsVerified()))
                .map(Player::getId)
                .toList();

        return Map.of(
                "teamId", teamId,
                "totalPaidCents", totalPaid,
                "totalOutstandingCents", totalOutstanding,
                "verifiedPlayerIds", verifiedPlayerIds,
                "rosterCount", teamPlayers.size(),
                "verifiedRosterCount", verifiedPlayerIds.size(),
                "unverifiedRosterCount", teamPlayers.size() - verifiedPlayerIds.size(),
                "payments", teamPayments
        );
    }

    private int parsePaidSlots(Payment payment) {
        if ("PLAYER_EVENT_ENTRY".equals(payment.getPaymentType())) {
            return 1;
        }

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

    private Team requireManagedTeam(String email, Long teamId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return requireManagedTeam(user, teamId);
    }

    private Team requireManagedTeam(User user, Long teamId) {
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        if (user.getRole() == UserRole.ADMIN) {
            return team;
        }

        return teamStaffRepository.findByUserIdAndTeamId(user.getId(), teamId)
                .filter(staff -> "ACTIVE".equals(staff.getStatus()))
                .map(TeamStaff::getTeam)
                .orElseThrow(() -> new AccessDeniedException("You are not authorized to manage this team"));
    }

    private EventRegistration requireManagedRegistration(User user, Long teamId, Long registrationId) {
        EventRegistration registration = registrationRepository.findById(registrationId)
                .orElseThrow(() -> new RuntimeException("Registration not found"));
        Team team = requireManagedTeam(user, teamId);
        if (!registration.getTeam().getId().equals(team.getId())) {
            throw new IllegalArgumentException("Registration does not belong to this team");
        }
        return registration;
    }
}
