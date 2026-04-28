package com.dtached.payment.infrastructure.repository;

import com.dtached.payment.domain.entity.StripeWebhookEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StripeWebhookEventRepository extends JpaRepository<StripeWebhookEvent, Long> {

    Page<StripeWebhookEvent> findAllByOrderByReceivedAtDesc(Pageable pageable);

    List<StripeWebhookEvent> findBySuccessFalseOrderByReceivedAtDesc(Pageable pageable);

    List<StripeWebhookEvent> findByStripeEventIdOrderByReceivedAtDesc(String stripeEventId);
}
