package com.dtached.payment.infrastructure.repository;

import com.dtached.payment.domain.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    // Derived queries traverse the @ManyToOne to the FK column (user.id, team.id).
    // Spring Data resolves p.user.id automatically — no explicit JPQL needed.
    List<Payment> findByUserId(Long userId);
    List<Payment> findByTeamId(Long teamId);
    Optional<Payment> findByStripeSessionId(String sessionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Payment> findAllByStripeSessionId(String sessionId);
    List<Payment> findByStatus(String status);
    List<Payment> findByPaymentType(String paymentType);
    List<Payment> findByUserIdAndStatus(Long userId, String status);
    List<Payment> findByCreatedAtAfter(LocalDateTime since);
    List<Payment> findByStatusAndCreatedAtBefore(String status, LocalDateTime before);
    List<Payment> findByCreatedAtBetween(LocalDateTime from, LocalDateTime to);
    Optional<Payment> findByStripePaymentIntentId(String stripePaymentIntentId);

    /**
     * Finds active (PENDING or COMPLETED) UNIFORM_REQUEST payments for a given
     * uniform request.
     *
     * <p>Matches in two ways to catch both the post-settle case (back-reference
     * via {@code uniform_requests.payment_id}) and the pre-settle concurrent case
     * (a PENDING payment for the same team whose description mentions the team
     * name is not reliable — instead we match on the Stripe session metadata
     * surrogate: any PENDING UNIFORM_REQUEST payment for the same team whose
     * draft was created for this request). Since {@code Payment} does not carry
     * {@code uniformRequestId} directly, the pre-settle leg relies on the
     * back-reference being stamped on the uniform request as soon as the draft
     * persists (see {@code UniformRequestCheckoutStrategy}).</p>
     *
     * <p>Used by {@code UniformRequestCheckoutStrategy.resolve} to prevent a
     * second checkout session from being created while another session is
     * already in flight or settled, and by {@code UniformQuoteService.sendQuote}
     * to cancel an in-flight session when an admin revises the quote amount.</p>
     */
    @Query("""
        SELECT p FROM Payment p, UniformRequest r
        WHERE r.id = :uniformRequestId
          AND r.payment IS NOT NULL
          AND p.id = r.payment.id
          AND p.paymentType = 'UNIFORM_REQUEST'
          AND p.status IN ('PENDING', 'COMPLETED')
    """)
    List<Payment> findActiveUniformRequestPayments(@Param("uniformRequestId") Long uniformRequestId);

    /**
     * Null out {@code event_registration_id} on all payments whose registration
     * id is in {@code ids}. Used when an admin force-deletes an event package
     * (cascade-deleting its registrations) so the payment rows survive for
     * accounting / Stripe reconciliation while the stale FK is cleared first,
     * avoiding a DB FK-violation.
     */
    @Modifying
    @Query("UPDATE Payment p SET p.eventRegistrationId = null WHERE p.eventRegistrationId IN :ids")
    int detachFromRegistrations(@Param("ids") Collection<Long> ids);

    /**
     * Aggregates payment status counts grouped by status. Returns rows of
     * {@code {status, count, sumAmountCents}}. Used by
     * {@code AdminOperationsService} (K.5, issue #834) for the payment
     * completion widget.
     *
     * <p>Soft-deleted payments are excluded automatically via the
     * {@code @SQLRestriction("deleted_at IS NULL")} on {@link com.dtached.payment.domain.entity.Payment}.
     */
    @Query("""
        SELECT p.status, COUNT(p), COALESCE(SUM(p.amountCents), 0)
        FROM Payment p
        GROUP BY p.status
    """)
    List<Object[]> paymentStatusAggregate();

    /**
     * Aggregates per-event payment counts and completed revenue. Rows of
     * {@code {eventId, eventName, totalCount, paidCount, paidRevenueCents}}.
     *
     * <p>Payments with no {@code event_registration_id} (or whose registration
     * has been detached) group into a null-event bucket
     * ({@code eventId = null, eventName = null}).
     *
     * <p>Uses a native SQL join through {@code event_registrations} →
     * {@code tournament_events} so H2 (test) and PostgreSQL (production) both
     * execute the same aggregate without relying on JPQL non-entity join syntax.
     * Soft-deleted payment rows are filtered by the {@code deleted_at IS NULL}
     * predicate, matching the entity-level {@code @SQLRestriction}.
     */
    @Query(value = """
        SELECT e.id                                       AS eventId,
               e.name                                     AS eventName,
               COUNT(p.id)                                AS totalCount,
               SUM(CASE WHEN p.status = 'COMPLETED' THEN 1 ELSE 0 END) AS paidCount,
               COALESCE(SUM(CASE WHEN p.status = 'COMPLETED' THEN p.amount_cents ELSE 0 END), 0) AS paidRevenueCents
          FROM payments p
          LEFT JOIN event_registrations r ON r.id = p.event_registration_id
          LEFT JOIN tournament_events   e ON e.id = r.event_id
         WHERE p.deleted_at IS NULL
         GROUP BY e.id, e.name
         ORDER BY CASE WHEN e.id IS NULL THEN 1 ELSE 0 END, e.id
    """, nativeQuery = true)
    List<Object[]> paymentsByEventAggregate();

    /**
     * Loads all non-soft-deleted payments whose {@code event_registration_id}
     * references a registration belonging to the given event, with the
     * {@code player} and {@code team} associations JOIN-FETCHed to avoid N+1.
     *
     * <p>The LEFT JOIN FETCH clauses are necessary because both {@code player}
     * and {@code team} are nullable on {@code Payment} — using INNER JOIN FETCH
     * would silently drop PLAYER_CARD_BY_COACH rows that have no team, and
     * TEAM_ENTRY rows that have no player.</p>
     *
     * <p>The subquery correlates via the unmanaged FK column
     * {@code p.eventRegistrationId} (a plain {@code Long} on the entity, not a
     * {@code @ManyToOne}) against the managed {@code EventRegistration.event.id}
     * association — this keeps the payment module free of a compile-time
     * {@code EventRegistration} import while still doing the join server-side.</p>
     *
     * <p>Soft-deleted payments are excluded automatically by
     * {@code @SQLRestriction("deleted_at IS NULL")} on the entity.</p>
     *
     * <p>Used by {@code CoachPaymentQueryService.listForEvent} (issue #825).</p>
     */
    @Query("""
        SELECT DISTINCT p FROM Payment p
        LEFT JOIN FETCH p.player
        LEFT JOIN FETCH p.team
        WHERE p.eventRegistrationId IN (
            SELECT r.id FROM EventRegistration r WHERE r.event.id = :eventId
        )
    """)
    List<Payment> findByEventIdViaRegistrations(@Param("eventId") Long eventId);

    /**
     * Returns the distinct event IDs of all events that have at least one
     * registration whose payment was initiated by a team the given user manages
     * (i.e., that user has a {@code TeamStaff} record on that team).
     *
     * <p>Used by {@code CoachPaymentQueryService.listForCoachDashboard} to
     * scope the event-payment query to events the coach actually manages, rather
     * than fetching all payments by team and cross-referencing client-side.</p>
     */
    @Query("""
        SELECT DISTINCT r.event.id FROM EventRegistration r
        WHERE r.team.id IN (
            SELECT s.team.id FROM TeamStaff s WHERE s.user.id = :userId
        )
    """)
    List<Long> findDistinctEventIdsManagedByUser(@Param("userId") Long userId);
}
