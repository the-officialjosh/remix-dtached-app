package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.model.enums.UserRole;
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
    public Map<String, String> createTeamEntryCheckout(String email, Long teamId, Long eventRegistrationId, Integer requestedSlots) throws StripeException {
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
                .setAutomaticTax(SessionCreateParams.AutomaticTax.builder().setEnabled(true).build())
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
     * Create a Stripe Checkout Session for a Player paying their own event slot.
     * The player must be on a team that is registered for the event.
     */
    @Transactional
    public Map<String, String> createPlayerEventCheckout(String email, Long eventRegistrationId) throws StripeException {
        if (!isStripeConfigured()) {
            throw new IllegalStateException("Payments are not yet available. Please try again later.");
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Player player = playerRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new RuntimeException("No player profile found"));

        EventRegistration registration = registrationRepository.findById(eventRegistrationId)
                .orElseThrow(() -> new RuntimeException("Registration not found"));

        // Ensure the player is on the registered team
        if (player.getTeam() == null || !player.getTeam().getId().equals(registration.getTeam().getId())) {
            throw new IllegalStateException("You are not on the team registered for this event.");
        }

        TournamentEvent event = registration.getEvent();
        if (event.getEntryFee() == null || event.getEntryFee().compareTo(java.math.BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("This event has no entry fee configured.");
        }

        int unpaid = registration.getPurchasedSlots() - registration.getPaidSlots();
        if (unpaid <= 0) {
            throw new IllegalStateException("All slots are already paid for this event.");
        }

        long unitPriceCents = event.getEntryFee().multiply(java.math.BigDecimal.valueOf(100)).longValue();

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
                                .setUnitAmount(unitPriceCents)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(event.getName() + " — Player Entry")
                                        .setDescription("1 slot for " + player.getFirstName() + " " + player.getLastName())
                                        .build())
                                .build())
                        .build())
                .putMetadata("payment_type", "PLAYER_EVENT_ENTRY")
                .putMetadata("user_id", user.getId().toString())
                .putMetadata("player_id", player.getId().toString())
                .putMetadata("event_registration_id", eventRegistrationId.toString())
                .putMetadata("slots_paid", "1")
                .build();

        Session session = Session.create(params);

        Payment payment = Payment.builder()
                .userId(user.getId())
                .playerId(player.getId())
                .teamId(registration.getTeam().getId())
                .stripeSessionId(session.getId())
                .amountCents((int) unitPriceCents)
                .currency("CAD")
                .status("PENDING")
                .paymentType("PLAYER_EVENT_ENTRY")
                .description("1 slot — " + event.getName() + " — " + player.getFirstName() + " " + player.getLastName())
                .eventRegistrationId(eventRegistrationId)
                .build();
        paymentRepository.save(payment);

        return Map.of("sessionId", session.getId(), "url", session.getUrl());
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
                int slots = entry.get("slots") != null ? ((Number) entry.get("slots")).intValue() : 1;

                EventRegistration reg = registrationRepository.findById(regId)
                        .orElseThrow(() -> new RuntimeException("Registration not found: " + regId));
                requireManagedTeam(coach, reg.getTeam().getId());

                TournamentEvent event = reg.getEvent();
                if (event.getEntryFee() == null || event.getEntryFee().compareTo(java.math.BigDecimal.ZERO) <= 0) {
                    continue;
                }

                int unpaid = reg.getPurchasedSlots() - reg.getPaidSlots();
                int slotsToPay = Math.min(slots, unpaid);
                if (slotsToPay <= 0) continue;

                long unitPriceCents = event.getEntryFee().multiply(java.math.BigDecimal.valueOf(100)).longValue();
                long lineTotal = unitPriceCents * slotsToPay;

                builder.addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity((long) slotsToPay)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency("cad")
                                .setUnitAmount(unitPriceCents)
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName(event.getName() + " — Team Entry")
                                        .setDescription(slotsToPay + " slot(s) for " + reg.getTeam().getName())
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
                        .description(slotsToPay + " slot(s) — " + event.getName() + " — " + reg.getTeam().getName())
                        .eventRegistrationId(regId)
                        .build());

                if (descParts.length() > 0) descParts.append(", ");
                descParts.append(event.getName()).append(": ").append(slotsToPay).append(" slot(s)");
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

        if ("checkout.session.completed".equals(event.getType())) {
            Session session = (Session) event.getDataObjectDeserializer()
                    .getObject().orElse(null);
            if (session != null) {
                handleCheckoutComplete(session);
            }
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
            payment.setStatus("COMPLETED");
            payment.setStripePaymentIntentId(session.getPaymentIntent());
            payment.setCompletedAt(LocalDateTime.now());
            paymentRepository.save(payment);

            // Fulfill based on type
            switch (payment.getPaymentType()) {
                case "PLAYER_CARD" -> fulfillPlayerCard(payment);
                case "TEAM_ENTRY", "PLAYER_EVENT_ENTRY" -> fulfillTeamEntry(payment);
                default -> log.warn("Unknown payment type: {}", payment.getPaymentType());
            }
        }

        log.info("Fulfilled {} payment(s) for session {}", payments.size(), session.getId());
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
        if (payment.getEventRegistrationId() != null) {
            registrationRepository.findById(payment.getEventRegistrationId()).ifPresent(reg -> {
                int slotsPaid = parsePaidSlots(payment);
                reg.setPaidSlots(reg.getPaidSlots() + slotsPaid);
                if (reg.getPaidSlots() >= reg.getPurchasedSlots()) {
                    reg.setStatus("CONFIRMED");
                }
                registrationRepository.save(reg);
                log.info("Registration {} — paid {} slots, total paid: {}/{}",
                        reg.getId(), slotsPaid, reg.getPaidSlots(), reg.getPurchasedSlots());
            });
        }

        if ("PLAYER_EVENT_ENTRY".equals(payment.getPaymentType()) && payment.getPlayerId() != null) {
            playerRepository.findById(payment.getPlayerId()).ifPresent(player -> {
                player.setIsVerified(true);
                playerRepository.save(player);
                log.info("Player {} verified via Player Event Entry purchase", player.getId());
            });
            return;
        }

        if (payment.getEventRegistrationId() == null) {
            return;
        }

        List<Player> coveredPlayers = eventRegistrationPlayerRepository.findByEventRegistrationId(payment.getEventRegistrationId())
                .stream()
                .filter(registrationPlayer -> Boolean.TRUE.equals(registrationPlayer.getCardCoveragePurchased()))
                .map(EventRegistrationPlayer::getPlayer)
                .toList();

        for (Player player : coveredPlayers) {
            player.setIsVerified(true);
            playerRepository.save(player);
        }

        log.info("Registration {} — {} covered players verified via Team Entry purchase",
                payment.getEventRegistrationId(), coveredPlayers.size());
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
