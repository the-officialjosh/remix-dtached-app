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
}
