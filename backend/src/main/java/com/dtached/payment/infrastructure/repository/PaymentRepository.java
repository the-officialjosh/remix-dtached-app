package com.dtached.payment.infrastructure.repository;

import com.dtached.payment.domain.entity.Payment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.time.LocalDateTime;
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
    Optional<Payment> findByStripePaymentIntentId(String stripePaymentIntentId);
}
