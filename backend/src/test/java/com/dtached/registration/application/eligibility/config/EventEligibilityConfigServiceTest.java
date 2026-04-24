package com.dtached.registration.application.eligibility.config;

import com.dtached.registration.application.eligibility.config.exception.InvalidRuleValueException;
import com.dtached.registration.application.eligibility.config.repository.EventEligibilityConfigAuditRepository;
import com.dtached.registration.application.eligibility.config.repository.EventEligibilityConfigRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventEligibilityConfigServiceTest {

    @Mock private EventEligibilityConfigRepository configRepository;
    @Mock private EventEligibilityConfigAuditRepository auditRepository;

    @InjectMocks private EventEligibilityConfigService service;

    @Test
    void resolveForEvent_mergesDefaultsWithOverrides() {
        EventEligibilityConfig override = EventEligibilityConfig.builder()
                .id(1L).eventId(10L).ruleType(EligibilityRuleType.REQUIRE_PAYMENT)
                .enabled(false).build();
        when(configRepository.findAllByEventId(10L)).thenReturn(List.of(override));

        Map<EligibilityRuleType, ResolvedRule> merged = service.resolveForEvent(10L);

        assertThat(merged).hasSize(EligibilityRuleType.values().length);
        assertThat(merged.get(EligibilityRuleType.REQUIRE_PAYMENT).enabled()).isFalse();
        assertThat(merged.get(EligibilityRuleType.REQUIRE_PAYMENT).overridden()).isTrue();
        // Untouched rule keeps its default.
        assertThat(merged.get(EligibilityRuleType.REQUIRE_CARD_VERIFY).enabled()).isTrue();
        assertThat(merged.get(EligibilityRuleType.REQUIRE_CARD_VERIFY).overridden()).isFalse();
    }

    @Test
    void update_rejectsValueShapeMismatch() {
        EventEligibilityConfigService.UpdateRuleCommand cmd =
                new EventEligibilityConfigService.UpdateRuleCommand(true, "not-a-number", "why", 5L);

        assertThatThrownBy(() ->
                service.update(10L, EligibilityRuleType.MIN_AGE, cmd))
                .isInstanceOf(InvalidRuleValueException.class);
    }

    @Test
    void update_writesAuditRow() {
        when(configRepository.findByEventIdAndRuleType(10L, EligibilityRuleType.REQUIRE_PAYMENT))
                .thenReturn(Optional.empty());
        when(configRepository.save(any(EventEligibilityConfig.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        EventEligibilityConfigService.UpdateRuleCommand cmd =
                new EventEligibilityConfigService.UpdateRuleCommand(false, null, "free clinic", 7L);
        service.update(10L, EligibilityRuleType.REQUIRE_PAYMENT, cmd);

        ArgumentCaptor<EventEligibilityConfigAudit> captor =
                ArgumentCaptor.forClass(EventEligibilityConfigAudit.class);
        verify(auditRepository).save(captor.capture());
        EventEligibilityConfigAudit audit = captor.getValue();
        assertThat(audit.getEventId()).isEqualTo(10L);
        assertThat(audit.getRuleType()).isEqualTo(EligibilityRuleType.REQUIRE_PAYMENT);
        assertThat(audit.getOldEnabled()).isNull();
        assertThat(audit.getNewEnabled()).isFalse();
        assertThat(audit.getReason()).isEqualTo("free clinic");
        assertThat(audit.getChangedByUserId()).isEqualTo(7L);
    }

    @Test
    void update_swallowsAuditFailure() {
        when(configRepository.findByEventIdAndRuleType(10L, EligibilityRuleType.REQUIRE_PAYMENT))
                .thenReturn(Optional.empty());
        when(configRepository.save(any(EventEligibilityConfig.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("audit table down"))
                .when(auditRepository).save(any(EventEligibilityConfigAudit.class));

        EventEligibilityConfigService.UpdateRuleCommand cmd =
                new EventEligibilityConfigService.UpdateRuleCommand(false, null, "why", 7L);

        // Must not propagate — the main transaction succeeds.
        service.update(10L, EligibilityRuleType.REQUIRE_PAYMENT, cmd);
    }

    @Test
    void isEnabled_returnsOverrideWhenPresent() {
        EventEligibilityConfig override = EventEligibilityConfig.builder()
                .eventId(10L).ruleType(EligibilityRuleType.REQUIRE_PAYMENT)
                .enabled(false).build();
        when(configRepository.findAllByEventId(10L)).thenReturn(List.of(override));

        assertThat(service.isEnabled(10L, EligibilityRuleType.REQUIRE_PAYMENT)).isFalse();
    }

    @Test
    void isEnabled_fallsBackToDefaultWhenNoOverride() {
        when(configRepository.findAllByEventId(10L)).thenReturn(List.of());

        // REQUIRE_PAYMENT defaults to TRUE.
        assertThat(service.isEnabled(10L, EligibilityRuleType.REQUIRE_PAYMENT)).isTrue();
        // ALLOW_DUPLICATE_DIVISION defaults to FALSE.
        assertThat(service.isEnabled(10L, EligibilityRuleType.ALLOW_DUPLICATE_DIVISION)).isFalse();
    }
}
