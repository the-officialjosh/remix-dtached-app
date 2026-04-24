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

import java.time.LocalDateTime;

/**
 * Append-only change log for {@link EventEligibilityConfig} (issue #885 H.11).
 *
 * <p>No {@code @SQLRestriction} — audit rows are never deleted. Both the
 * before and after values are captured for diffability; {@code null}
 * {@code old_*} columns mean "row was newly created", {@code null}
 * {@code new_*} columns mean "override reset to defaults".
 */
@Entity
@Table(name = "event_eligibility_config_audit")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@SuperBuilder
@EqualsAndHashCode(of = "id", callSuper = false)
public class EventEligibilityConfigAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", nullable = false, length = 64)
    private EligibilityRuleType ruleType;

    @Column(name = "old_enabled")
    private Boolean oldEnabled;

    @Column(name = "new_enabled")
    private Boolean newEnabled;

    @Column(name = "old_rule_value", length = 255)
    private String oldValue;

    @Column(name = "new_rule_value", length = 255)
    private String newValue;

    @Column(columnDefinition = "TEXT")
    private String reason;

    @Column(name = "changed_at", insertable = false, updatable = false)
    private LocalDateTime changedAt;

    @Column(name = "changed_by")
    private Long changedByUserId;
}
