package com.dtached.uniform.infrastructure.email;

import com.dtached.notification.port.EmailPort;
import com.dtached.uniform.application.service.UniformRequestQuoted;
import com.dtached.uniform.application.service.UniformRequestService;
import com.dtached.uniform.domain.entity.UniformRequest;
import com.dtached.uniform.domain.event.UniformRequestSubmitted;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
@RequiredArgsConstructor
public class UniformEmailListener {

    private final EmailPort emailPort;
    private final UniformRequestService uniformService;

    @Value("${dtached.uniform.admin-recipient:info@dtachedsports.com}")
    private String adminRecipient;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retry(name = "email", fallbackMethod = "onSubmittedFallback")
    public void onSubmitted(UniformRequestSubmitted event) {
        UniformRequest req = uniformService.getById(event.uniformRequestId());
        String teamName = req.getTeam() != null ? req.getTeam().getName() : "Unknown team";
        String subject = "New uniform request from " + teamName;
        String body = "A new uniform request has been submitted.\n\n"
                + "Request ID: " + req.getId() + "\n"
                + "Team: " + teamName + "\n"
                + "Roster size: " + req.getRoster().size() + "\n"
                + "Design path: " + req.getDesignPath() + "\n\n"
                + "Review it in the admin console.";
        emailPort.sendCustomAdminEmail(adminRecipient, "Dtached Admin", subject, body);
    }

    @SuppressWarnings("unused")
    public void onSubmittedFallback(UniformRequestSubmitted event, Throwable ex) {
        log.error("Failed to send uniform-submitted email for request {}: {}",
                event.uniformRequestId(), ex.getMessage());
    }

    /**
     * Notify the submitting coach that an admin sent (or revised) a quote.
     * Fires after the {@code UniformQuoteService.sendQuote} transaction commits.
     */
    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Retry(name = "email", fallbackMethod = "onQuotedFallback")
    public void onQuoted(UniformRequestQuoted event) {
        UniformRequest req = uniformService.getById(event.uniformRequestId());
        if (req.getSubmittedBy() == null || req.getSubmittedBy().getEmail() == null) {
            log.warn("Cannot send quote-ready email — no submitter on request {}",
                    event.uniformRequestId());
            return;
        }
        String coachEmail = req.getSubmittedBy().getEmail();
        String firstName = req.getSubmittedBy().getFirstName();
        if (firstName == null || firstName.isBlank()) firstName = "Coach";
        String teamName = req.getTeam() != null ? req.getTeam().getName() : "your team";

        int amountCents = req.getQuoteAmountCents() != null ? req.getQuoteAmountCents() : 0;
        String amountFormatted = String.format("%.2f", amountCents / 100.0);
        String currency = req.getQuoteCurrency() != null ? req.getQuoteCurrency() : "CAD";

        String subject = "Your uniform quote is ready";
        StringBuilder body = new StringBuilder();
        body.append("Hi ").append(firstName).append(",\n\n");
        body.append("Your quote for ").append(teamName).append(" is ready.\n\n");
        body.append("Quote total: ").append(amountFormatted).append(" ").append(currency).append("\n");
        if (req.getQuoteNotes() != null && !req.getQuoteNotes().isBlank()) {
            body.append("\nNotes:\n").append(req.getQuoteNotes()).append("\n");
        }
        body.append("\nSign in to your coach dashboard to review and pay.\n");

        emailPort.sendCustomAdminEmail(coachEmail, firstName, subject, body.toString());
    }

    @SuppressWarnings("unused")
    public void onQuotedFallback(UniformRequestQuoted event, Throwable ex) {
        log.error("Failed to send uniform-quote-ready email for request {}: {}",
                event.uniformRequestId(), ex.getMessage());
    }
}
