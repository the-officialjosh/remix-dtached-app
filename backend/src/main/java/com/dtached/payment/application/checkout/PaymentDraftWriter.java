package com.dtached.payment.application.checkout;

import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Persists the draft {@link Payment} rows a strategy produced, stamping each
 * with the Stripe session id the orchestrator got back from
 * {@link StripeSessionGateway#create}.
 *
 * <p>Strategies never touch {@link PaymentRepository} directly. Keeping the
 * write here means the {@code stripeSessionId} side effect is guaranteed to
 * run in the same transaction as the orchestrator's own save ordering — a
 * detail strategy code shouldn't have to think about.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentDraftWriter {

    private final PaymentRepository paymentRepository;

    /** Persist one draft payment. Returns the saved row with generated id. */
    public Payment persistOne(Payment draft, String stripeSessionId) {
        draft.setStripeSessionId(stripeSessionId);
        return paymentRepository.save(draft);
    }

    /** Persist a set of drafts (bulk checkout). Returns the saved rows in order. */
    public List<Payment> persist(List<Payment> drafts, String stripeSessionId) {
        List<Payment> saved = new ArrayList<>(drafts.size());
        for (Payment draft : drafts) {
            saved.add(persistOne(draft, stripeSessionId));
        }
        return saved;
    }
}
