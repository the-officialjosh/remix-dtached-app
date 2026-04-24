package com.dtached.payment.application.checkout;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.payment.domain.entity.Payment;
import com.dtached.payment.infrastructure.repository.PaymentRepository;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.enums.UniformRequestStatus;
import com.dtached.uniform.infrastructure.repository.UniformRequestRepository;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * {@link CheckoutStrategy} for {@link CheckoutIntent.UniformRequestPayment} —
 * coach paying the admin-quoted amount on a uniform request (issue #101,
 * Plan 3).
 *
 * <p>Unlike every other strategy, the price is dynamic: it's read from
 * {@link UniformRequest#getQuoteAmountCents()} set by the admin via
 * {@code UniformQuoteService.sendQuote}. No {@code PricingTier} is involved.
 * </p>
 *
 * <p>The request must be in {@link UniformRequestStatus#QUOTED} to start a
 * checkout; the actor must be the coach who submitted the request
 * ({@code submittedBy}).</p>
 *
 * <p>On {@code settle()}, the strategy stamps {@code UniformRequest.payment}
 * so that {@code UniformPaidListener} (AFTER_COMMIT on {@code PaymentFulfilled})
 * can locate the request by {@code payment_id}. The actual QUOTED → PAID flip
 * lives in the listener to keep the payment module free of uniform
 * side-effect logic.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class UniformRequestCheckoutStrategy
        implements CheckoutStrategy<CheckoutIntent.UniformRequestPayment> {

    private final UserService userService;
    private final UniformRequestRepository uniformRepo;
    private final StripeSessionGateway stripe;
    private final PaymentRepository paymentRepo;

    @Override
    public Class<CheckoutIntent.UniformRequestPayment> intentType() {
        return CheckoutIntent.UniformRequestPayment.class;
    }

    @Override
    public ResolvedCheckout resolve(CheckoutIntent.UniformRequestPayment intent) {
        User actor = userService.findByEmail(intent.actorEmail());
        UniformRequest req = uniformRepo.findById(intent.uniformRequestId())
                .orElseThrow(() -> new IllegalStateException(
                        "Uniform request not found: " + intent.uniformRequestId()));

        if (req.getStatus() != UniformRequestStatus.QUOTED) {
            throw new IllegalStateException(
                    "Uniform request is not quoted; status=" + req.getStatus());
        }
        if (req.getSubmittedBy() == null
                || !req.getSubmittedBy().getId().equals(actor.getId())) {
            throw new AccessDeniedException(
                    "Only the submitting coach may pay this quote");
        }
        // Block a second checkout while another UNIFORM_REQUEST payment is
        // still PENDING or already COMPLETED for this request — prevents a
        // double-charge when a coach opens two tabs on the same quote (issue
        // #101 code review — Critical #1).
        List<Payment> active = paymentRepo.findActiveUniformRequestPayments(req.getId());
        if (!active.isEmpty()) {
            throw new IllegalStateException(
                    "A payment is already in progress or completed for this request");
        }
        Integer amount = req.getQuoteAmountCents();
        if (amount == null || amount <= 0) {
            throw new IllegalStateException("Quote amount is missing or invalid");
        }
        String currency = req.getQuoteCurrency() != null ? req.getQuoteCurrency() : "CAD";
        String teamName = req.getTeam() != null ? req.getTeam().getName() : "team";

        String description = "Uniform request — " + teamName;

        SessionCreateParams params = stripe.baseBuilder(intent.actorEmail())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(SessionCreateParams.LineItem.PriceData.builder()
                                .setCurrency(currency.toLowerCase())
                                .setUnitAmount(amount.longValue())
                                .setProductData(SessionCreateParams.LineItem.PriceData.ProductData.builder()
                                        .setName("Team Uniforms — " + teamName)
                                        .setDescription(description)
                                        .build())
                                .build())
                        .build())
                .putAllMetadata(IntentEnvelope.encode(intent, actor.getId()))
                .build();

        Payment draft = Payment.builder()
                .user(actor)
                .team(req.getTeam())
                .amountCents(amount)
                .currency(currency)
                .status("PENDING")
                .paymentType("UNIFORM_REQUEST")
                .description(description)
                .build();

        // Persist the draft immediately and stamp the back-reference on the
        // uniform request so a concurrent resolve() for the same request hits
        // the findActiveUniformRequestPayments guard above. Strategies normally
        // defer persistence to PaymentDraftWriter; this early save is a
        // deliberate exception for the concurrency gate. PaymentDraftWriter
        // will later set the Stripe session id on the same row via save().
        Payment savedDraft = paymentRepo.save(draft);
        req.setPayment(savedDraft);
        uniformRepo.save(req);

        return new ResolvedCheckout(params, List.of(savedDraft), amount.longValue(), currency);
    }

    /**
     * Called by the orchestrator right after the Payment row flips to COMPLETED.
     * Stamps the payment on the UniformRequest so the AFTER_COMMIT listener on
     * {@code PaymentFulfilled} can find the request by payment id and flip
     * QUOTED → PAID.
     */
    @Override
    public void settle(Payment payment, String stripeSessionId,
                       Map<String, String> stripeMetadata) {
        String idStr = stripeMetadata != null ? stripeMetadata.get("uniform_request_id") : null;
        if (idStr == null || idStr.isBlank()) {
            log.warn("UniformRequest settle: missing uniform_request_id in metadata for payment {} (session {})",
                    payment.getId(), stripeSessionId);
            return;
        }
        long uniformRequestId;
        try {
            uniformRequestId = Long.parseLong(idStr);
        } catch (NumberFormatException ex) {
            log.warn("UniformRequest settle: unparseable uniform_request_id={} for payment {}",
                    idStr, payment.getId());
            return;
        }
        uniformRepo.findById(uniformRequestId).ifPresentOrElse(req -> {
            // Defense-in-depth (issue #101 code review — Important #6): if the
            // request is already linked to a different payment row, do not
            // overwrite it. resolve() now stamps the back-reference at draft
            // time; settle() re-stamping would only flip payment for an
            // already-stamped request if something raced past the resolve()
            // gate — log and bail instead of silently replacing the link.
            Payment existing = req.getPayment();
            if (existing != null && !existing.getId().equals(payment.getId())) {
                log.warn(
                        "UniformRequest {} already linked to payment {}; refusing to overwrite with payment {} (session {})",
                        uniformRequestId, existing.getId(), payment.getId(), stripeSessionId);
                return;
            }
            req.setPayment(payment);
            uniformRepo.save(req);
            log.info("UniformRequest {} linked to payment {} (session {})",
                    uniformRequestId, payment.getId(), stripeSessionId);
        }, () -> log.warn(
                "UniformRequest settle: request {} not found for payment {}",
                uniformRequestId, payment.getId()));
    }
}
