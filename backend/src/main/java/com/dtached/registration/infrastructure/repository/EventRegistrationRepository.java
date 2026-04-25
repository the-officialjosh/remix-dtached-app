package com.dtached.registration.infrastructure.repository;

import com.dtached.registration.domain.entity.EventRegistration;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface EventRegistrationRepository extends JpaRepository<EventRegistration, Long> {

    @EntityGraph(attributePaths = {"event", "team", "division", "selectedPackage"})
    List<EventRegistration> findByEventId(Long eventId);

    @EntityGraph(attributePaths = {"event", "division", "selectedPackage"})
    List<EventRegistration> findByTeamId(Long teamId);

    Optional<EventRegistration> findByEventIdAndTeamId(Long eventId, Long teamId);

    @EntityGraph(attributePaths = {"event", "team", "division", "selectedPackage"})
    List<EventRegistration> findByEventIdAndStatus(Long eventId, String status);

    long countByEventId(Long eventId);

    long countBySelectedPackageId(Long packageId);

    long countByDivisionId(Long divisionId);

    @Query("SELECT r.id FROM EventRegistration r WHERE r.selectedPackage.id = :packageId")
    List<Long> findIdsBySelectedPackageId(Long packageId);

    /**
     * Single-query checkout hydration — used by
     * {@code com.dtached.event.infrastructure.adapter.DefaultEventQueryPort} to populate a
     * {@code CheckoutContext} without triggering lazy-load traversal.
     *
     * <p>The explicit {@code JOIN FETCH}es replace 3-4 separate queries when
     * Payment used to read {@code reg.getEvent()}, {@code reg.getTeam()},
     * {@code reg.getSelectedPackage()} through lazy associations.</p>
     */
    @Query("SELECT r FROM EventRegistration r "
            + "JOIN FETCH r.event "
            + "JOIN FETCH r.team "
            + "LEFT JOIN FETCH r.selectedPackage "
            + "WHERE r.id = :id")
    Optional<EventRegistration> findByIdWithEventTeamPackage(Long id);

    /**
     * Batched variant of {@link #findByIdWithEventTeamPackage} for bulk checkout
     * flows — hydrates N registrations in a single round trip.
     *
     * <p>Used by the bulk-coach checkout strategy so that a single Stripe
     * session covering {@code N} registrations executes O(1) DB round trips for
     * registration hydration instead of O(N).</p>
     *
     * <p>Result order is not guaranteed to match the input id order; callers
     * that need lookup-by-id should index the result into a {@code Map} by
     * {@link EventRegistration#getId()}.</p>
     */
    @Query("SELECT r FROM EventRegistration r "
            + "JOIN FETCH r.event "
            + "JOIN FETCH r.team "
            + "LEFT JOIN FETCH r.selectedPackage "
            + "WHERE r.id IN :ids")
    List<EventRegistration> findAllByIdWithEventTeamPackage(List<Long> ids);

    @org.springframework.data.jpa.repository.Modifying
    @Query("DELETE FROM EventRegistration r WHERE r.id IN :ids")
    int deleteByIdIn(java.util.Collection<Long> ids);

    /**
     * Coach-facing list query: loads all registrations for a team with their
     * linked Payment eagerly fetched to avoid N+1 queries when the coach
     * registration list renders payment status badges.
     *
     * <p>The Payment association on EventRegistration is {@code @ManyToOne LAZY};
     * without this query every row would trigger an extra SELECT to load the
     * payment. The {@code LEFT JOIN FETCH} handles unlinked registrations (no
     * payment row yet) by returning {@code null} for {@code r.payment}.
     *
     * <p>Issue #846.
     */
    @Query("SELECT r FROM EventRegistration r "
            + "LEFT JOIN FETCH r.payment "
            + "JOIN FETCH r.event "
            + "JOIN FETCH r.team "
            + "LEFT JOIN FETCH r.selectedPackage "
            + "WHERE r.team.id = :teamId")
    List<EventRegistration> findByTeamIdWithPayment(Long teamId);

    /**
     * Registration count grouped by event + division, for the admin ops
     * overview (K.2, issue #815). Divisions may be null (un-assigned
     * registrations) — the projection emits a row with nulls for those.
     *
     * <p>Result columns: {@code eventId, eventName, divisionId, divisionName, count}.
     */
    @Query("SELECT e.id, e.name, "
            + "       d.id, d.name, "
            + "       COUNT(r) "
            + "  FROM EventRegistration r "
            + "  JOIN r.event e "
            + "  LEFT JOIN r.division d "
            + " GROUP BY e.id, e.name, d.id, d.name "
            + " ORDER BY e.id, d.id")
    List<Object[]> countByEventAndDivision();

    /**
     * Roster-completion aggregate for the admin ops overview (K.4, issue
     * #828). Returns a single row:
     * {@code [totalRegistrations, totalSlotsPurchased, teamsRosterComplete]}.
     * {@code totalSlotsPurchased} sums {@code purchasedSlots} across all
     * registrations; {@code teamsRosterComplete} counts those with
     * {@code roster_locked = true}.
     *
     * <p>The player-filled count is computed separately from
     * {@code EventRegistrationPlayer} so soft-deleted rows are respected
     * via the repository's @SQLRestriction.
     */
    @Query("SELECT COUNT(r), "
            + "       COALESCE(SUM(r.purchasedSlots), 0), "
            + "       COALESCE(SUM(CASE WHEN r.rosterLocked = true THEN 1L ELSE 0L END), 0L) "
            + "  FROM EventRegistration r")
    List<Object[]> rosterCompletionAggregate();
}
