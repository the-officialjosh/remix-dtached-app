package com.dtached.registration.application.eligibility.config;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;

/**
 * Per-event override of a default eligibility rule (issue #885 H.11).
 *
 * <p>Foreign keys are stored as plain {@code Long} columns (loose FKs) — this
 * mirrors the checkin module and avoids importing {@code TournamentEvent} /
 * {@code User} JPA entities into the eligibility package. Referential
 * integrity is enforced at the DB via {@code REFERENCES} in V99.
 *
 * <p>Soft-deleted rows are filtered via {@link SQLRestriction}. The partial
 * unique index in V99 keeps "one active override per (event, rule_type)"
 * while still allowing historical soft-deleted rows to coexist.
 */
@Entity
@Table(name = "event_eligibility_config")
@SQLRestriction("deleted_at IS NULL")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
public class EventEligibilityConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", nullable = false, length = 64)
    private EligibilityRuleType ruleType;

    @Column(nullable = false)
    private Boolean enabled;

    @Column(name = "rule_value", length = 255)
    private String value;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "created_by")
    private Long createdByUserId;

    @Column(name = "updated_at", insertable = false)
    private LocalDateTime updatedAt;

    @Column(name = "updated_by")
    private Long updatedByUserId;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;
}
