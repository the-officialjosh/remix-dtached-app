package com.dtached.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "event_registrations")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class EventRegistration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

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

    @Column(name = "registered_at", nullable = false)
    @Builder.Default
    private LocalDateTime registeredAt = LocalDateTime.now();

    @OneToMany(mappedBy = "eventRegistration", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EventRegistrationPlayer> registrationPlayers;
}
