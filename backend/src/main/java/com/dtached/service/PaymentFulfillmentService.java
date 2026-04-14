package com.dtached.service;

import com.dtached.events.CheckoutCompleted;
import com.dtached.events.PaymentFulfilled;
import com.dtached.model.Payment;
import com.dtached.payment.port.RegistrationFulfillment;
import com.dtached.payment.port.RegistrationFulfillmentGateway;
import com.dtached.repository.PaymentRepository;
import com.dtached.repository.PlayerRepository;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Charge;
import com.stripe.model.Dispute;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Consumes Stripe webhook events and updates {@link Payment} rows.
 *
 * <p>Per RFC C1, this service imports ZERO Event models — registration updates
 * travel exclusively as sealed {@link RegistrationFulfillment} intents through
 * the {@link RegistrationFulfillmentGateway} port.
 *
 * <p>Per RFC B1 (#328), downstream side effects (receipt emails, in-app
 * notifications, audit trail for non-disputed flows) are no longer inline: this
 * service publishes {@link PaymentFulfilled} per completed payment and one
 * {@link CheckoutCompleted} per session. Listeners in
 * {@code com.dtached.events.listener} own the subsequent fanout.
 *
 * <p>Dispute handling stays inline with a direct
 * {@link AuditService#logAction audit call} — it is a single-step
 * status update, not a fanout orchestration, and we want the audit to fail the
 * transaction if persistence fails.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentFulfillmentService {

    private final PaymentRepository paymentRepository;
    private final PlayerRepository playerRepository;
    private final RegistrationFulfillmentGateway fulfillmentGateway;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;

    @Value("${stripe.webhook-secret:whsec_placeholder}")
    private String webhookSecret;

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

        int fulfilled = 0;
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

            // RFC B1: downstream side effects (receipt email, in-app notification)
            // are now handled by AFTER_COMMIT listeners on PaymentFulfilled.
            events.publishEvent(PaymentFulfilled.of(
                    payment.getId(),
                    payment.getUserId(),
                    payment.getPaymentType(),
                    payment.getAmountCents(),
                    payment.getCurrency(),
                    targetIdFor(payment)));
            fulfilled++;
        }

        // One CheckoutCompleted per session (distinct from per-payment fanout) —
        // lets a listener tie together bulk-payment UX like "3 registrations
        // confirmed in one receipt".
        if (fulfilled > 0) {
            Payment primary = payments.get(0);
            events.publishEvent(CheckoutCompleted.of(
                    primary.getId(),
                    primary.getUserId(),
                    session.getId(),
                    BigDecimal.valueOf(primary.getAmountCents())
                            .movePointLeft(2),
                    primary.getCurrency(),
                    primary.getPaymentType(),
                    targetIdFor(primary)));
        }

        log.info("Fulfilled {} payment(s) for session {}", payments.size(), session.getId());
    }

    /** Map a payment to the id of its downstream target (player, registration, …). */
    private Long targetIdFor(Payment payment) {
        return switch (payment.getPaymentType()) {
            case "PLAYER_CARD" -> payment.getPlayerId();
            case "TEAM_ENTRY", "PLAYER_EVENT_ENTRY", "PACKAGE_UPGRADE" -> payment.getEventRegistrationId();
            default -> null;
        };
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
                // Propagate to the registration if this payment backed one. The
                // adapter is idempotent via JPA identity on the same txn.
                if (payment.getEventRegistrationId() != null
                        && isRegistrationPayment(payment)) {
                    fulfillmentGateway.apply(
                            new RegistrationFulfillment.Refunded(payment.getEventRegistrationId()));
                }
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

        try {
            fulfillmentGateway.apply(new RegistrationFulfillment.TeamEntryPaid(
                    payment.getEventRegistrationId(),
                    parsePaidSlots(payment)));
        } catch (java.util.NoSuchElementException ex) {
            log.error("CRITICAL: Payment {} fulfilled but registration {} not found!",
                    payment.getId(), payment.getEventRegistrationId());
        }

        // Legacy: verify covered players if PLAYER_EVENT_ENTRY
        if ("PLAYER_EVENT_ENTRY".equals(payment.getPaymentType()) && payment.getPlayerId() != null) {
            playerRepository.findById(payment.getPlayerId()).ifPresent(player -> {
                player.setIsVerified(true);
                playerRepository.save(player);
                log.info("Player {} verified via Player Event Entry purchase", player.getId());
            });
        }
    }

    private void fulfillPackageUpgrade(Payment payment, Map<String, String> sessionMetadata) {
        if (payment.getEventRegistrationId() == null) return;

        String newPkgIdStr = sessionMetadata != null ? sessionMetadata.get("new_package_id") : null;
        if (newPkgIdStr == null) {
            log.warn("No new_package_id in session metadata for PACKAGE_UPGRADE payment {}; skipping upgrade", payment.getId());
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

    /**
     * Does this payment back an event registration (team entry or upgrade)?
     * Used to decide whether a refund should propagate to the registration.
     */
    private boolean isRegistrationPayment(Payment payment) {
        String type = payment.getPaymentType();
        return "TEAM_ENTRY".equals(type)
                || "PLAYER_EVENT_ENTRY".equals(type)
                || "PACKAGE_UPGRADE".equals(type);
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
}
