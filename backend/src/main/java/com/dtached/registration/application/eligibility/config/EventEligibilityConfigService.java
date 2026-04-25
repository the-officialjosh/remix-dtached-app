package com.dtached.registration.application.eligibility.config;

import com.dtached.registration.application.eligibility.config.exception.InvalidRuleValueException;
import com.dtached.registration.application.eligibility.config.repository.EventEligibilityConfigAuditRepository;
import com.dtached.registration.application.eligibility.config.repository.EventEligibilityConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Resolves the effective eligibility-rule configuration for an event
 * (issue #885 H.11).
 *
 * <p>Defaults live in {@link #DEFAULTS}; per-event rows in
 * {@code event_eligibility_config} layer on top. Rule beans call
 * {@link #isEnabled(Long, EligibilityRuleType)} / {@link #valueFor(Long, EligibilityRuleType)}
 * instead of reading the DB directly so the merge logic stays in one place.
 *
 * <p>Audit writes are best-effort — a failure in the audit table must never
 * roll back the main transaction (same pattern as the rest of the codebase).
 *
 * <p>Caching: no Spring cache manager is currently configured for this key
 * in the project (verified against {@code @Cacheable} usages). Adding one
 * here would be a free win for hot-read paths but is out of scope for the
 * MVP slice. Revisit once a dedicated cache manager is introduced.
 */
@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class EventEligibilityConfigService {

    /**
     * Hardwired defaults. Numeric rules default to {@code disabled + null value}
     * — "not configured" rather than "zero". Boolean rules default to whatever
     * the current production behaviour is (payment required, card verify
     * required, duplicate registrations rejected).
     */
    static final Map<EligibilityRuleType, ResolvedRule> DEFAULTS;
    static {
        Map<EligibilityRuleType, ResolvedRule> m = new EnumMap<>(EligibilityRuleType.class);
        m.put(EligibilityRuleType.REQUIRE_PAYMENT,
                new ResolvedRule(EligibilityRuleType.REQUIRE_PAYMENT, true, null, false));
        m.put(EligibilityRuleType.REQUIRE_CARD_VERIFY,
                new ResolvedRule(EligibilityRuleType.REQUIRE_CARD_VERIFY, true, null, false));
        m.put(EligibilityRuleType.ALLOW_DUPLICATE_DIVISION,
                new ResolvedRule(EligibilityRuleType.ALLOW_DUPLICATE_DIVISION, false, null, false));
        m.put(EligibilityRuleType.ALLOW_DUPLICATE_TEAM,
                new ResolvedRule(EligibilityRuleType.ALLOW_DUPLICATE_TEAM, false, null, false));
        m.put(EligibilityRuleType.FREEZE_DIVISION_AFTER_MINUTE,
                new ResolvedRule(EligibilityRuleType.FREEZE_DIVISION_AFTER_MINUTE, false, null, false));
        m.put(EligibilityRuleType.MAX_PLAYERS_PER_TEAM,
                new ResolvedRule(EligibilityRuleType.MAX_PLAYERS_PER_TEAM, false, null, false));
        m.put(EligibilityRuleType.MIN_AGE,
                new ResolvedRule(EligibilityRuleType.MIN_AGE, false, null, false));
        m.put(EligibilityRuleType.GRACE_PERIOD_MINUTES,
                new ResolvedRule(EligibilityRuleType.GRACE_PERIOD_MINUTES, false, null, false));
        DEFAULTS = Map.copyOf(m);
    }

    private final EventEligibilityConfigRepository configRepository;
    private final EventEligibilityConfigAuditRepository auditRepository;

    /**
     * Command payload for {@link #update}. {@code valueType} is the client's
     * declared shape — we validate it against {@code ruleType.expectedValueType()}
     * before touching the DB so bad input fails fast.
     */
    public record UpdateRuleCommand(
            boolean enabled,
            String value,
            String reason,
            Long updatedByUserId
    ) {}

    /**
     * Returns the merged default + override view for the given event. The
     * result always contains one entry per {@link EligibilityRuleType}.
     */
    @Transactional(readOnly = true)
    public Map<EligibilityRuleType, ResolvedRule> resolveForEvent(Long eventId) {
        Map<EligibilityRuleType, ResolvedRule> resolved = new EnumMap<>(DEFAULTS);
        if (eventId == null) return resolved;

        for (EventEligibilityConfig override : configRepository.findAllByEventId(eventId)) {
            resolved.put(override.getRuleType(), new ResolvedRule(
                    override.getRuleType(),
                    Boolean.TRUE.equals(override.getEnabled()),
                    override.getValue(),
                    true
            ));
        }
        return resolved;
    }

    /**
     * Upserts the override for (eventId, ruleType) and writes an audit row.
     * Throws {@link InvalidRuleValueException} when the submitted value does
     * not match the rule's expected {@link EligibilityRuleType.ValueType}.
     */
    public EventEligibilityConfig update(Long eventId, EligibilityRuleType ruleType, UpdateRuleCommand cmd) {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(ruleType, "ruleType");
        Objects.requireNonNull(cmd, "cmd");
        validateValue(ruleType, cmd.value());

        Optional<EventEligibilityConfig> existing =
                configRepository.findByEventIdAndRuleType(eventId, ruleType);

        Boolean oldEnabled = existing.map(EventEligibilityConfig::getEnabled).orElse(null);
        String oldValue = existing.map(EventEligibilityConfig::getValue).orElse(null);

        EventEligibilityConfig entity = existing.orElseGet(() -> EventEligibilityConfig.builder()
                .eventId(eventId)
                .ruleType(ruleType)
                .createdByUserId(cmd.updatedByUserId())
                .build());
        entity.setEnabled(cmd.enabled());
        entity.setValue(cmd.value());
        entity.setUpdatedByUserId(cmd.updatedByUserId());
        entity.setDeletedAt(null); // un-soft-delete if this was previously reset

        EventEligibilityConfig saved = configRepository.save(entity);

        writeAudit(eventId, ruleType, oldEnabled, cmd.enabled(), oldValue, cmd.value(),
                cmd.reason(), cmd.updatedByUserId());
        return saved;
    }

    /**
     * Soft-deletes every override for this event and writes an audit entry
     * per rule. "Reset to defaults" is the reason string used for each audit
     * row; callers can supply their own reason via {@link #update} instead.
     */
    public void resetToDefaults(Long eventId, Long adminUserId) {
        Objects.requireNonNull(eventId, "eventId");
        List<EventEligibilityConfig> overrides = configRepository.findAllByEventId(eventId);
        LocalDateTime now = LocalDateTime.now();

        for (EventEligibilityConfig override : overrides) {
            Boolean oldEnabled = override.getEnabled();
            String oldValue = override.getValue();
            override.setDeletedAt(now);
            override.setUpdatedByUserId(adminUserId);
            configRepository.save(override);
            writeAudit(eventId, override.getRuleType(), oldEnabled, null, oldValue, null,
                    "Reset to defaults", adminUserId);
        }
    }

    /**
     * Paged change history for an event — newest first (driven by the
     * repository query's {@code OrderByChangedAtDesc}).
     */
    @Transactional(readOnly = true)
    public Page<EventEligibilityConfigAudit> history(Long eventId, Pageable pageable) {
        return auditRepository.findByEventIdOrderByChangedAtDesc(eventId, pageable);
    }

    /** Convenience for rule beans — returns the effective enabled flag. */
    @Transactional(readOnly = true)
    public boolean isEnabled(Long eventId, EligibilityRuleType ruleType) {
        ResolvedRule r = resolveForEvent(eventId).get(ruleType);
        return r != null && r.enabled();
    }

    /** Convenience for rule beans — returns the effective value (may be empty). */
    @Transactional(readOnly = true)
    public Optional<String> valueFor(Long eventId, EligibilityRuleType ruleType) {
        ResolvedRule r = resolveForEvent(eventId).get(ruleType);
        if (r == null || r.value() == null || r.value().isBlank()) return Optional.empty();
        return Optional.of(r.value());
    }

    private void validateValue(EligibilityRuleType ruleType, String value) {
        EligibilityRuleType.ValueType expected = ruleType.expectedValueType();
        if (value == null || value.isBlank()) {
            // Null/blank is fine for booleans (enabled flag is authoritative)
            // and for numeric rules that are simply being toggled off.
            return;
        }
        switch (expected) {
            case BOOLEAN -> {
                if (!"true".equalsIgnoreCase(value) && !"false".equalsIgnoreCase(value)) {
                    throw new InvalidRuleValueException(
                            "Rule " + ruleType + " expects a boolean value; got: " + value);
                }
            }
            case INT -> {
                try {
                    Integer.parseInt(value);
                } catch (NumberFormatException ex) {
                    throw new InvalidRuleValueException(
                            "Rule " + ruleType + " expects an integer value; got: " + value);
                }
            }
            case NONE -> {
                throw new InvalidRuleValueException(
                        "Rule " + ruleType + " does not accept a value");
            }
        }
    }

    private void writeAudit(Long eventId, EligibilityRuleType ruleType,
                            Boolean oldEnabled, Boolean newEnabled,
                            String oldValue, String newValue,
                            String reason, Long changedByUserId) {
        try {
            EventEligibilityConfigAudit audit = EventEligibilityConfigAudit.builder()
                    .eventId(eventId)
                    .ruleType(ruleType)
                    .oldEnabled(oldEnabled)
                    .newEnabled(newEnabled)
                    .oldValue(oldValue)
                    .newValue(newValue)
                    .reason(reason)
                    .changedByUserId(changedByUserId)
                    .build();
            auditRepository.save(audit);
        } catch (RuntimeException ex) {
            // Best-effort: never let an audit failure roll back the caller's
            // business transaction. Surface at WARN for ops visibility.
            log.warn("Failed to write eligibility config audit for event={} rule={}: {}",
                    eventId, ruleType, ex.getMessage());
        }
    }
}
