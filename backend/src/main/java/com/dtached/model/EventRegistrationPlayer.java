package com.dtached.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "event_registration_players", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"event_registration_id", "player_id"})
})
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class EventRegistrationPlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_registration_id", nullable = false)
    private EventRegistration eventRegistration;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @Column(name = "card_coverage_purchased", nullable = false)
    @Builder.Default
    private Boolean cardCoveragePurchased = false;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    // --- Bidirectional relationship helpers (issue #243) -------------------
    // EventRegistration is the parent with orphanRemoval = true. Use these
    // helpers instead of the Lombok setter so the parent's
    // registrationPlayers collection stays consistent in-memory.

    /**
     * Attaches this entry to the given registration, keeping both sides of
     * the bidirectional relationship in sync.
     *
     * <p>If this entry was attached to a different registration, it is
     * removed from that parent's collection first. Passing {@code null} is
     * equivalent to {@link #removeFromRegistration()}.
     */
    public void assignToRegistration(EventRegistration registration) {
        if (this.eventRegistration == registration) {
            if (registration != null && !registration.getRegistrationPlayers().contains(this)) {
                registration.getRegistrationPlayers().add(this);
            }
            return;
        }
        if (this.eventRegistration != null) {
            this.eventRegistration.getRegistrationPlayers().remove(this);
        }
        this.eventRegistration = registration;
        if (registration != null && !registration.getRegistrationPlayers().contains(this)) {
            registration.getRegistrationPlayers().add(this);
        }
    }

    /**
     * Detaches this entry from its current registration, keeping both sides
     * in sync. No-op if the entry has no registration.
     */
    public void removeFromRegistration() {
        if (this.eventRegistration == null) {
            return;
        }
        this.eventRegistration.getRegistrationPlayers().remove(this);
        this.eventRegistration = null;
    }
}
