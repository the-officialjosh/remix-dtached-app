package com.dtached.uniform.application.event;

import com.dtached.payment.domain.event.PaymentFulfilled;
import com.dtached.uniform.application.service.UniformStatusMachine;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Listens for {@link PaymentFulfilled} and flips the matching
 * {@link UniformRequest} from QUOTED to PAID (issue #101, Plan 3).
 *
 * <p>The strategy's {@code settle()} already stamped
 * {@code UniformRequest.payment} to the new Payment row; this listener reverses
 * that link via {@link UniformRequestRepository#findByPayment_Id(Long)} and
 * applies the status transition plus an audit row.</p>
 *
 * <p>Fired AFTER_COMMIT of the webhook-side transaction, and runs in its own
 * transaction so any failure here does not roll back payment settlement.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class UniformPaidListener {

    private final UniformRequestRepository requestRepo;
    private final UniformRequestStatusEventRepository eventRepo;
    private final UniformStatusMachine statusMachine;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onPaid(PaymentFulfilled event) {
        if (!"UNIFORM_REQUEST".equals(event.paymentType())) return;

        requestRepo.findByPayment_Id(event.paymentId()).ifPresentOrElse(req -> {
            if (req.getStatus() == UniformRequestStatus.PAID) {
                log.info("UniformRequest {} already PAID (payment {}); idempotent skip",
                        req.getId(), event.paymentId());
                return;
            }
            // Route the transition through the central status machine instead
            // of open-coding the QUOTED-only check, so replays from unexpected
            // states (e.g. a CANCELLED request) are rejected uniformly and
            // kept as warn-logs — a replayed PAID event must never crash the
            // listener.
            try {
                statusMachine.assertTransition(req.getStatus(), UniformRequestStatus.PAID);
            } catch (IllegalStateException ex) {
                log.warn("UniformRequest {} received PAID event but transition rejected: {}",
                        req.getId(), ex.getMessage());
                return;
            }
            UniformRequestStatus previous = req.getStatus();
            req.setStatus(UniformRequestStatus.PAID);
            requestRepo.save(req);

            // Audit — best-effort per CLAUDE.md.
            try {
                eventRepo.save(UniformRequestStatusEvent.builder()
                        .uniformRequest(req)
                        .fromStatus(previous)
                        .toStatus(UniformRequestStatus.PAID)
                        .note("Payment " + event.paymentId() + " fulfilled")
                        .build());
            } catch (Exception e) {
                log.warn("Failed to write status event for paid request {}: {}",
                        req.getId(), e.getMessage());
            }
            log.info("UniformRequest {} transitioned QUOTED -> PAID on payment {}",
                    req.getId(), event.paymentId());
        }, () -> log.warn(
                "Received UNIFORM_REQUEST PaymentFulfilled for payment {} but no uniform request has that payment_id",
                event.paymentId()));
    }
}
