package com.dtached.uniform.application.service;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.entity.UniformRequestStatusEvent;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.dtached.uniform.infrastructure.repository.UniformRequestStatusEventRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Admin-side service for sending / revising quotes on a uniform request.
 *
 * <p>Part of Plan 3 of issue #101. A quote may be sent on a PENDING request
 * (transitioning it to QUOTED) or revised on an already-QUOTED one. Any other
 * source state is rejected — the status machine allows QUOTED -> QUOTED to
 * model the revise-in-place case.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class UniformQuoteService {

    private static final Set<UniformRequestStatus> QUOTABLE = Set.of(
            UniformRequestStatus.PENDING, UniformRequestStatus.QUOTED);

    private final UniformRequestRepository requestRepo;
    private final UniformRequestStatusEventRepository eventRepo;
    private final UserService userService;
    private final UniformStatusMachine statusMachine;
    private final ApplicationEventPublisher events;
    private final PaymentRepository paymentRepo;

    /**
     * Admin sends or revises a quote on a uniform request.
     *
     * @throws IllegalArgumentException non-positive amount or missing request
     * @throws IllegalStateException    request is not in PENDING or QUOTED
     */
    @Transactional
    public UniformRequest sendQuote(long requestId,
                                     int amountCents,
                                     String currency,
                                     String quoteNotes,
                                     String actorEmail) {
        if (amountCents <= 0) {
            throw new IllegalArgumentException("Quote amount must be positive");
        }
        User admin = userService.findByEmail(actorEmail);
        UniformRequest req = requestRepo.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Uniform request not found: " + requestId));

        if (!QUOTABLE.contains(req.getStatus())) {
            throw new IllegalStateException(
                    "Cannot quote a request in status " + req.getStatus());
        }
        // status machine allows QUOTED -> QUOTED (revise) and PENDING -> QUOTED
        statusMachine.assertTransition(req.getStatus(), UniformRequestStatus.QUOTED);

        UniformRequestStatus previous = req.getStatus();

        // Invalidate any in-flight Stripe checkout linked to this request —
        // admin is revising the amount, so the coach must re-initiate to pay
        // the new total (issue #101 code review — Important #2). Kept
        // defensive: CANCELLED status, no refund (nothing is charged yet).
        List<Payment> active = paymentRepo.findActiveUniformRequestPayments(req.getId());
        for (Payment p : active) {
            if ("PENDING".equals(p.getStatus())) {
                p.setStatus("CANCELLED");
                paymentRepo.save(p);
                log.info("Quote revised on request {} — cancelled pending payment {}",
                        requestId, p.getId());
            }
        }

        req.setQuoteAmountCents(amountCents);
        req.setQuoteCurrency(currency);
        // null = leave existing notes untouched; empty string = explicitly
        // clear notes (Important #3). Previously coerced at the controller
        // which destroyed notes on any revise that didn't re-submit them.
        if (quoteNotes != null) {
            req.setQuoteNotes(quoteNotes);
        }
        req.setQuotedAt(LocalDateTime.now());
        req.setQuotedBy(admin);
        req.setStatus(UniformRequestStatus.QUOTED);

        UniformRequest saved = requestRepo.save(req);

        // Audit — best-effort per CLAUDE.md: never roll back the caller's tx.
        try {
            eventRepo.save(UniformRequestStatusEvent.builder()
                    .uniformRequest(saved)
                    .fromStatus(previous)
                    .toStatus(UniformRequestStatus.QUOTED)
                    .changedBy(admin)
                    .note(previous == UniformRequestStatus.QUOTED
                            ? "Admin revised quote"
                            : "Admin sent quote")
                    .build());
        } catch (Exception e) {
            log.warn("Failed to write status event for quote on request {}: {}",
                    requestId, e.getMessage());
        }

        events.publishEvent(new UniformRequestQuoted(saved.getId(), previous, admin.getId()));
        log.info("Quote {} on request {} by admin {} — {} {} cents",
                previous == UniformRequestStatus.QUOTED ? "revised" : "sent",
                requestId, admin.getId(), currency, amountCents);
        return saved;
    }
}
