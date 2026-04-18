package com.dtached.payment.domain.entity;

import com.dtached.shared.domain.entity.SoftDeletableEntity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import com.dtached.auth.domain.entity.User;
import com.dtached.player.domain.entity.Player;
import com.dtached.team.domain.entity.Team;

@Entity
@Table(name = "payments")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
public class Payment extends SoftDeletableEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @JsonIgnoreProperties({"password", "players", "staff", "hibernateLazyInitializer", "handler"})
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id")
    @JsonIgnoreProperties({"team", "user", "hibernateLazyInitializer", "handler"})
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    @JsonIgnoreProperties({"players", "staff", "hibernateLazyInitializer", "handler"})
    private Team team;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "pricing_tier_id")
    private PricingTier pricingTier;

    @Column(name = "stripe_session_id")
    private String stripeSessionId;

    @Column(name = "stripe_payment_intent_id")
    private String stripePaymentIntentId;

    @Column(name = "amount_cents", nullable = false)
    private Integer amountCents;

    @Column(length = 3, nullable = false)
    @Builder.Default
    private String currency = "CAD";

    @Column(length = 30, nullable = false)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "payment_type", length = 30, nullable = false)
    private String paymentType;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "event_registration_id")
    private Long eventRegistrationId;

    /**
     * For PACKAGE_UPGRADE payments: the target package the team is upgrading to.
     * Persisted at checkout time so the webhook settle path can resolve it from
     * the Payment row instead of relying on Stripe session metadata integrity.
     */
    @Column(name = "new_package_id")
    private Long newPackageId;

    /**
     * Domain-event timestamp: the instant the payment was confirmed as complete
     * (distinct from {@link com.dtached.shared.domain.entity.BaseEntity#createdAt}).
     *
     * <p>A payment row is created in {@code PENDING} status — with {@code createdAt}
     * populated by {@link org.hibernate.annotations.CreationTimestamp} — and only
     * later transitions to {@code COMPLETED} when the Stripe webhook arrives.
     * {@code completedAt} captures that settlement moment; it remains {@code null}
     * until the payment is settled.
     */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    /** Instant the payment was fully refunded. Null for PENDING / COMPLETED rows. */
    @Column(name = "refunded_at")
    private LocalDateTime refundedAt;

    /** Reason supplied at full refund time, for audit and admin UX. */
    @Column(name = "refund_reason", length = 255)
    private String refundReason;

    // ─── Behavior methods (issue #200) ──────────────────────────────────────
    // Encapsulates payment state transitions in the entity so callers can't
    // forget one of the companion field stamps. See PR #513 (Player.release)
    // for the pilot pattern.

    /**
     * Transition this payment from {@code PENDING} to {@code COMPLETED},
     * stamping {@link #completedAt}.
     *
     * <p>Guards against double-settlement: calling this on a payment that
     * has already reached any other state (COMPLETED, REFUNDED, DISPUTED…)
     * throws {@link IllegalStateException} without mutating any field.
     *
     * @throws IllegalStateException if the payment is not currently PENDING
     */
    public void markPaid() {
        if (!"PENDING".equals(this.status)) {
            throw new IllegalStateException("Payment is already " + this.status);
        }
        this.status = "COMPLETED";
        this.completedAt = LocalDateTime.now();
    }

    /**
     * Transition this payment from {@code COMPLETED} to {@code REFUNDED},
     * stamping {@link #refundedAt} and capturing {@code reason} on
     * {@link #refundReason}.
     *
     * <p>Models only the full-refund path. Partial refunds continue to go
     * through {@code PaymentService.refundPayment} which sets
     * {@code PARTIALLY_REFUNDED} directly — the partial flow keeps the
     * payment partly claimable, which is a different state machine.
     *
     * @param reason non-null, non-blank human-readable reason
     * @throws IllegalArgumentException if {@code reason} is null or blank
     * @throws IllegalStateException    if the payment isn't currently COMPLETED
     */
    public void refund(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Refund reason must not be blank");
        }
        if (!"COMPLETED".equals(this.status)) {
            throw new IllegalStateException("Payment is already " + this.status);
        }
        this.status = "REFUNDED";
        this.refundedAt = LocalDateTime.now();
        this.refundReason = reason;
    }
}
