package com.dtached.payment.domain.entity;

import com.dtached.shared.domain.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

/**
 * Audit row for every Stripe webhook delivery (#943).
 *
 * <p>Persists regardless of success/failure so the operator has a forensic
 * trail when Stripe reports failed deliveries. Independent of the
 * application logs (which Railway rotates) and independent of the
 * {@code Payment} table (so a webhook that never reaches the orchestrator
 * is still recorded here).
 */
@Entity
@Table(name = "stripe_webhook_event")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
public class StripeWebhookEvent extends BaseEntity {

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    /** Stripe's evt_xxxx id; null if signature verification failed first. */
    @Column(name = "stripe_event_id")
    private String stripeEventId;

    @Column(name = "event_type")
    private String eventType;

    @Column(nullable = false)
    private Boolean success;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "payload_excerpt", columnDefinition = "TEXT")
    private String payloadExcerpt;

    @Column(name = "signature_present", nullable = false)
    private Boolean signaturePresent;

    @Column(name = "response_status")
    private Integer responseStatus;
}
