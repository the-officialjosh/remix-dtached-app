package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.repository.*;
import com.stripe.Stripe;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
    private final EventRegistrationRepository registrationRepository;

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

        Player player = playerRepository.findByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));

        if (Boolean.TRUE.equals(player.getIsVerified())) {
            throw new IllegalStateException("Player is already verified");
        }

        PricingTier tier = pricingTierRepository.findByName("PLAYER_CARD")
                .orElseThrow(() -> new RuntimeException("PLAYER_CARD tier not found"));

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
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

        // Verify coach is on the same team
        boolean isStaffOnTeam = player.getTeam().getStaff().stream()
                .anyMatch(ts -> ts.getUser().getId().equals(coach.getId()));
        if (!isStaffOnTeam) {
            throw new IllegalStateException("You are not authorized to pay for this player");
        }

        PricingTier tier = pricingTierRepository.findByName("PLAYER_CARD")
                .orElseThrow(() -> new RuntimeException("PLAYER_CARD tier not found"));

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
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
    public Map<String, String> createTeamEntryCheckout(String email, Long teamId, Long eventRegistrationId, Integer requestedSlots) throws StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments are not yet available. Please try again later.");
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new RuntimeException("Team not found"));

        if (eventRegistrationId == null) {
            throw new IllegalArgumentException("eventRegistrationId is required for team entry checkout.");
        }

        EventRegistration registration = registrationRepository.findById(eventRegistrationId)
                .orElseThrow(() -> new RuntimeException("Registration not found"));

        TournamentEvent event = registration.getEvent();
        if (event.getEntryFee() == null || event.getEntryFee().compareTo(java.math.BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("This event has no entry fee configured.");
        }

        // entryFee is in dollars (BigDecimal), convert to cents
        long unitPriceCents = event.getEntryFee().multiply(java.math.BigDecimal.valueOf(100)).longValue();

        int unpaid = registration.getPurchasedSlots() - registration.getPaidSlots();
        if (unpaid <= 0) {
            throw new IllegalStateException("All slots are already paid for this registration.");
        }
        int slotsToPay = requestedSlots != null ? Math.min(requestedSlots, unpaid) : unpaid;

        long totalCents = unitPriceCents * slotsToPay;

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setSuccessUrl(frontendUrl + "?payment=success")
                .setCancelUrl(frontendUrl + "?payment=cancelled")
                .setCustomerEmail(email)
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity((long) slotsToPay)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("cad")
                                .setUnitAmount(unitPriceCents)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(event.getName() + " — Team Entry")
                                        .setDescription(slotsToPay + " slot(s) for " + team.getName())
                                        .build())
                                .build())
                        .build())
                .putMetadata("payment_type", "TEAM_ENTRY")
                .putMetadata("user_id", user.getId().toString())
                .putMetadata("team_id", team.getId().toString())
                .putMetadata("slots_paid", String.valueOf(slotsToPay))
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
                .description(slotsToPay + " slot(s) — " + event.getName() + " — " + team.getName())
                .eventRegistrationId(eventRegistrationId)
                .build();
        paymentRepository.save(payment);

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

        if ("checkout.session.completed".equals(event.getType())) {
            Session session = (Session) event.getDataObjectDeserializer()
                    .getObject().orElse(null);
            if (session != null) {
                handleCheckoutComplete(session);
            }
        }
    }

    private void handleCheckoutComplete(Session session) {
        Payment payment = paymentRepository.findByStripeSessionId(session.getId())
                .orElse(null);
        if (payment == null) {
            log.warn("No payment found for session: {}", session.getId());
            return;
        }

        payment.setStatus("COMPLETED");
        payment.setStripePaymentIntentId(session.getPaymentIntent());
        payment.setCompletedAt(LocalDateTime.now());
        paymentRepository.save(payment);

        // Fulfill based on type
        switch (payment.getPaymentType()) {
            case "PLAYER_CARD" -> fulfillPlayerCard(payment);
            case "TEAM_ENTRY" -> fulfillTeamEntry(payment);
            default -> log.warn("Unknown payment type: {}", payment.getPaymentType());
        }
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
        if (payment.getTeamId() != null) {
            // Increment paidSlots on the linked registration
            if (payment.getEventRegistrationId() != null) {
                registrationRepository.findById(payment.getEventRegistrationId()).ifPresent(reg -> {
                    // Parse slots paid from stripe metadata stored on the payment description
                    int slotsPaid = 1;
                    try {
                        // Description format: "X slot(s) — TeamName"
                        String desc = payment.getDescription();
                        if (desc != null && desc.contains(" slot")) {
                            slotsPaid = Integer.parseInt(desc.split(" ")[0]);
                        }
                    } catch (Exception ignored) {}

                    reg.setPaidSlots(reg.getPaidSlots() + slotsPaid);
                    if (reg.getPaidSlots() >= reg.getPurchasedSlots()) {
                        reg.setStatus("CONFIRMED");
                    }
                    registrationRepository.save(reg);
                    log.info("Registration {} — paid {} slots, total paid: {}/{}",
                            reg.getId(), slotsPaid, reg.getPaidSlots(), reg.getPurchasedSlots());
                });
            }

            List<Player> teamPlayers = playerRepository.findByTeamId(payment.getTeamId());
            for (Player player : teamPlayers) {
                player.setIsVerified(true);
                playerRepository.save(player);
            }
            log.info("Team {} — {} players verified via Team Entry purchase",
                    payment.getTeamId(), teamPlayers.size());
        }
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
}
