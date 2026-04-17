package com.dtached.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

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
     * (distinct from {@link com.dtached.model.BaseEntity#createdAt}).
     *
     * <p>A payment row is created in {@code PENDING} status — with {@code createdAt}
     * populated by {@link org.hibernate.annotations.CreationTimestamp} — and only
     * later transitions to {@code COMPLETED} when the Stripe webhook arrives.
     * {@code completedAt} captures that settlement moment; it remains {@code null}
     * until the payment is settled.
     */
    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
