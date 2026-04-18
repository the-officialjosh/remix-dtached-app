package com.dtached.team.application.provisioning;

import com.dtached.coach.domain.entity.CoachApplication;
import com.dtached.auth.domain.entity.User;

import java.util.Objects;
import java.util.UUID;
import com.dtached.team.application.provisioning.TeamProvisioningCommand;

/**
 * Non-business metadata surrounding a {@link TeamProvisioningCommand}:
 * <ul>
 *   <li><b>Source</b> — the flow that triggered provisioning. Lets downstream
 *       listeners diverge (email template, audit phrasing) without callers
 *       leaking {@code if} branches into their own code.</li>
 *   <li><b>adminUserId</b> — who pushed the button, when known. Useful for
 *       audit attribution; {@code null} on public-form paths where an
 *       unauthenticated user submitted.</li>
 *   <li><b>idempotencyKey</b> — optional caller-supplied key for deduping
 *       admin-direct calls. {@code null} when not supplied; never generated
 *       server-side here (that is the caller's contract).</li>
 *   <li><b>correlationId</b> — always present; generated when absent. Threaded
 *       through the published event so stack traces in async listeners can
 *       be stitched back to the originating request.</li>
 * </ul>
 */
public record ProvisioningContext(
        Source source,
        Long adminUserId,
        String idempotencyKey,
        UUID correlationId
) {

    public enum Source {
        /** Admin filled the onboard form directly. */
        ADMIN_DIRECT,
        /** Admin clicked "approve & provision" on an existing coach application. */
        COACH_APPLICATION_APPROVAL,
        /** Admin approved a legacy public onboarding-request submission. */
        ONBOARDING_REQUEST_APPROVAL,
    }

    public ProvisioningContext {
        Objects.requireNonNull(source, "source");
        if (correlationId == null) {
            correlationId = UUID.randomUUID();
        }
    }

    /** Admin direct-provision, with an optional idempotency key for safe retries. */
    public static ProvisioningContext adminDirect(User admin, String idempotencyKey) {
        return new ProvisioningContext(
                Source.ADMIN_DIRECT,
                admin == null ? null : admin.getId(),
                idempotencyKey,
                UUID.randomUUID());
    }

    /**
     * Admin-approved coach application. {@code admin} may be {@code null} if the
     * approving context cannot resolve the current principal (legacy code path).
     */
    public static ProvisioningContext fromApplication(CoachApplication app, User admin) {
        Objects.requireNonNull(app, "app");
        return new ProvisioningContext(
                Source.COACH_APPLICATION_APPROVAL,
                admin == null ? null : admin.getId(),
                "coach-app-" + app.getId(),
                UUID.randomUUID());
    }

    /** Admin-approved public onboarding-request submission. */
    public static ProvisioningContext fromOnboardingRequest(Long requestId, User admin) {
        Objects.requireNonNull(requestId, "requestId");
        return new ProvisioningContext(
                Source.ONBOARDING_REQUEST_APPROVAL,
                admin == null ? null : admin.getId(),
                "onboarding-req-" + requestId,
                UUID.randomUUID());
    }
}
