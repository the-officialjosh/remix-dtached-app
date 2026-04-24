package com.dtached.admin.application.service;

import com.dtached.event.api.request.UpdateEventRequest;
import com.dtached.event.application.service.EventService;
import com.dtached.payment.application.service.PaymentService;
import com.dtached.registration.domain.entity.EventRegistration;
import com.dtached.registration.infrastructure.repository.EventRegistrationRepository;
import com.stripe.exception.StripeException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Admin-only: cancel an event and cascade-refund every COMPLETED payment
 * attached to its registrations. See issue #874.
 *
 * <p>Lives in the admin module because it coordinates writes across two
 * bounded contexts — {@link EventService} flips the event status, and
 * {@link PaymentService} issues the Stripe refunds. Admin is the only
 * module allowed to depend on both service layers.
 *
 * <p>Refund failures do not abort the cascade — the service reports per-row
 * errors and continues so a single dead Stripe row cannot prevent the rest
 * of the registrations from being refunded. Stripe itself is the source of
 * truth for actual refund state; the retry path is the admin UI re-issuing
 * the refund against the specific payment that failed.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AdminEventCancellationService {

    private final EventRegistrationRepository eventRegistrationRepository;
    private final PaymentService paymentService;
    private final EventService eventService;

    @Transactional
    public EventCancellationResult cancelEventAndRefund(Long eventId, String adminEmail) {
        List<EventRegistration> registrations = eventRegistrationRepository.findByEventId(eventId);

        int refunded = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        for (EventRegistration reg : registrations) {
            if (reg.getPayment() == null) {
                skipped++;
                continue;
            }
            String status = reg.getPayment().getStatus();
            if (!"COMPLETED".equals(status)) {
                // PENDING / REFUNDED / FAILED rows don't need a refund.
                skipped++;
                continue;
            }
            Long paymentId = reg.getPayment().getId();
            try {
                paymentService.refundPayment(paymentId, adminEmail, null);
                refunded++;
            } catch (StripeException | RuntimeException e) {
                log.error("Event {} cancellation — refund failed for payment {}: {}",
                        eventId, paymentId, e.getMessage());
                errors.add("payment " + paymentId + ": " + e.getMessage());
            }
        }

        UpdateEventRequest cancel = UpdateEventRequest.builder().status("CANCELLED").build();
        eventService.updateEvent(eventId, cancel);

        log.info("Event {} cancelled by {} — {} registrations, {} refunded, {} skipped, {} errors",
                eventId, adminEmail, registrations.size(), refunded, skipped, errors.size());

        return new EventCancellationResult(registrations.size(), refunded, skipped, errors);
    }

    public record EventCancellationResult(
            int totalRegistrations,
            int refundedCount,
            int skippedCount,
            List<String> errors
    ) {}
}
