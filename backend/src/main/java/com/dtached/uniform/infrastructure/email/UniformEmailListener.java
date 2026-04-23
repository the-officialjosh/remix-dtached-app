package com.dtached.uniform.infrastructure.email;

import com.dtached.notification.port.EmailPort;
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
}
