package com.dtached.dtached.service;

import com.dtached.dtached.model.*;
import com.dtached.dtached.repository.*;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Charge;
import com.stripe.model.Dispute;
import com.stripe.model.Event;
import com.stripe.model.checkout.Session;
import com.stripe.net.Webhook;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentFulfillmentService {

    private final PaymentRepository paymentRepository;
    private final PlayerRepository playerRepository;
    private final EventRegistrationRepository registrationRepository;
    private final com.dtached.dtached.repository.EventPackageRepository packageRepository;
    private final AuditService auditService;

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
