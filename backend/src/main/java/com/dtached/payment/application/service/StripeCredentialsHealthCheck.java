package com.dtached.payment.application.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;

/**
 * Loud-on-startup sanity check for Stripe credentials (#943).
 *
 * <p>If {@code stripe.webhook-secret} or {@code stripe.secret-key} is still
 * the placeholder value AND we're running in a non-dev profile, log an
 * obvious banner so the operator notices in Railway logs without needing
 * a webhook to fail first. Does not crash the app — keeps dev/test
 * workflows working without real Stripe creds.
 */
@Component
@Slf4j
public class StripeCredentialsHealthCheck {

    private static final Set<String> SAFE_PROFILES = Set.of("dev", "test", "local");

    private final String webhookSecret;
    private final String secretKey;
    private final Environment environment;

    public StripeCredentialsHealthCheck(
            @Value("${stripe.webhook-secret:whsec_placeholder}") String webhookSecret,
            @Value("${stripe.secret-key:sk_test_placeholder}") String secretKey,
            Environment environment) {
        this.webhookSecret = webhookSecret;
        this.secretKey = secretKey;
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        boolean isSafeProfile = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(SAFE_PROFILES::contains);
        if (isSafeProfile) {
            return;
        }

        boolean webhookPlaceholder = "whsec_placeholder".equals(webhookSecret)
                || webhookSecret == null || webhookSecret.isBlank();
        boolean keyPlaceholder = "sk_test_placeholder".equals(secretKey)
                || secretKey == null || secretKey.isBlank();

        if (webhookPlaceholder || keyPlaceholder) {
            log.error("════════════════════════════════════════════════════════════════════");
            log.error("[STRIPE] CONFIGURATION ALERT — running in profile {} but credentials are placeholders:",
                    Arrays.toString(environment.getActiveProfiles()));
            if (keyPlaceholder)     log.error("[STRIPE]   • STRIPE_SECRET_KEY is unset or placeholder — checkouts will fail");
            if (webhookPlaceholder) log.error("[STRIPE]   • STRIPE_WEBHOOK_SECRET is unset or placeholder — webhook signature verification will reject every delivery");
            log.error("[STRIPE] Set the corresponding env vars in Railway and redeploy. See #943.");
            log.error("════════════════════════════════════════════════════════════════════");
        } else {
            log.info("[STRIPE] credentials present (profile={})", Arrays.toString(environment.getActiveProfiles()));
        }
    }
}
