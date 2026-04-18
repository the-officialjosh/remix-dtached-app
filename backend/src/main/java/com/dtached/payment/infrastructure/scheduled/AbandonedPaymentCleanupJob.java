package com.dtached.payment.infrastructure.scheduled;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Scheduled job to expire abandoned PENDING payments.
 * Runs daily at 4 AM -- marks any PENDING payment older than 24 hours as EXPIRED.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AbandonedPaymentCleanupJob {

    private final PaymentRepository paymentRepository;

    @Scheduled(cron = "0 0 4 * * *") // 4 AM daily
    public void expireAbandonedPayments() {
        LocalDateTime cutoff = LocalDateTime.now().minusHours(24);
        List<Payment> abandoned = paymentRepository.findByStatusAndCreatedAtBefore("PENDING", cutoff);
        for (Payment p : abandoned) {
            p.setStatus("EXPIRED");
            paymentRepository.save(p);
        }
        if (!abandoned.isEmpty()) {
            log.info("Expired {} abandoned PENDING payments older than 24h", abandoned.size());
        }
    }
}
