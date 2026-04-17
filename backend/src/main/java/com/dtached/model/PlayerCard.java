package com.dtached.model;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

@Entity
@Table(name = "player_cards")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class PlayerCard extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false, unique = true)
    private Player player;

    @Column(name = "card_number")
    private String cardNumber;

    @Column(nullable = false)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "payment_status", nullable = false)
    @Builder.Default
    private String paymentStatus = "PENDING";

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    /**
     * Activate this player card after membership approval.
     *
     * <p>Flips {@code status} to {@code ACTIVE}. Centralizing the transition here
     * ensures every approval path (membership approval flow in
     * {@link com.dtached.service.PlayerMembershipService#approvePlayerMembership})
     * touches exactly this one field — prior to this the rule was a bare
     * {@code setStatus("ACTIVE")} scattered in service code.
     *
     * @throws IllegalStateException if the card is already ACTIVE (prevents
     *                               re-activation from silently resetting any
     *                               downstream audit trail)
     */
    public void activate() {
        if ("ACTIVE".equals(this.status)) {
            throw new IllegalStateException("PlayerCard is already active");
        }
        this.status = "ACTIVE";
    }

    /**
     * Mark this player card as paid after successful payment.
     *
     * <p>Flips {@code paymentStatus} to {@code PAID}. Centralizing the transition
     * here ensures all payment-completion paths (see
     * {@link com.dtached.service.PlayerMembershipService#activateAfterPayment})
     * apply the same single-field mutation with a consistent guard.
     *
     * @throws IllegalStateException if payment has already been confirmed
     *                               (prevents accidental double-payment processing)
     */
    public void confirmPayment() {
        if ("PAID".equals(this.paymentStatus)) {
            throw new IllegalStateException("PlayerCard payment is already confirmed");
        }
        this.paymentStatus = "PAID";
    }
}
