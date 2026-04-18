package com.dtached.registration.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.event.domain.entity.TournamentEvent;
import com.dtached.event.domain.entity.EventDivision;
import com.dtached.team.domain.entity.Team;
import com.dtached.event.domain.entity.EventPackage;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "event_registrations")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
public class EventRegistration extends BaseEntity {

    /**
     * Optimistic-lock version column.
     * Guards against the race condition in concurrent {@code updateTeamRegistration}
     * calls — JPA throws {@link jakarta.persistence.OptimisticLockException} when
     * two writers attempt to overwrite the same row version (fixes issue #230).
     */
    @Version
    private Long version;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private TournamentEvent event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "division_id")
    private EventDivision division;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_id")
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "package_id")
    private EventPackage selectedPackage;

    @Column(nullable = false)
    @Builder.Default
    private String status = "PENDING";

    @Column(name = "payment_status", nullable = false)
    @Builder.Default
    private String paymentStatus = "UNPAID";

    @Column(name = "roster_locked")
    @Builder.Default
    private Boolean rosterLocked = false;

    @Column(name = "purchased_slots")
    @Builder.Default
    private Integer purchasedSlots = 0;

    @Column(name = "paid_slots")
    @Builder.Default
    private Integer paidSlots = 0;

    private String notes;

    /**
     * Domain-event timestamp: the instant the team confirmed their registration (distinct
     * from {@link com.dtached.shared.domain.entity.BaseEntity#createdAt}).
     *
     * <p>A row may be inserted in a {@code PENDING} draft state — with {@code createdAt}
     * populated by {@link org.hibernate.annotations.CreationTimestamp} — before the
     * registration is formally confirmed and {@code registeredAt} is set.  The two
     * timestamps therefore capture different business moments and must not be merged.
     */
    @Column(name = "registered_at", nullable = false)
    @Builder.Default
    private LocalDateTime registeredAt = LocalDateTime.now();

    @OneToMany(mappedBy = "eventRegistration", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<EventRegistrationPlayer> registrationPlayers = new ArrayList<>();

    // --- Bidirectional relationship helpers (issue #243) -------------------
    // orphanRemoval = true fires whenever an EventRegistrationPlayer leaves
    // this collection. These helpers keep both sides in sync so orphan
    // removal behaves predictably and validators/listeners see the real
    // in-memory graph before flush.

    /**
     * Adds a registration-player link to this registration, keeping both
     * sides of the bidirectional relationship in sync. If the child was
     * attached to a different registration, it is moved off that parent
     * first.
     */
    public void addRegistrationPlayer(EventRegistrationPlayer entry) {
        if (entry == null) {
            return;
        }
        entry.assignToRegistration(this);
    }

    /**
     * Removes a registration-player link from this registration, keeping
     * both sides in sync. No-op if the child belongs to a different
     * registration.
     */
    public void removeRegistrationPlayer(EventRegistrationPlayer entry) {
        if (entry == null || entry.getEventRegistration() != this) {
            return;
        }
        entry.removeFromRegistration();
    }
}
