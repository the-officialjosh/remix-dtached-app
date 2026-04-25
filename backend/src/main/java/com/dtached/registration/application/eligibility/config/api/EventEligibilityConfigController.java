package com.dtached.registration.application.eligibility.config.api;

import com.dtached.auth.application.service.UserService;
import com.dtached.auth.domain.entity.User;
import com.dtached.registration.application.eligibility.config.EligibilityRuleType;
import com.dtached.registration.application.eligibility.config.EventEligibilityConfig;
import com.dtached.registration.application.eligibility.config.EventEligibilityConfigAudit;
import com.dtached.registration.application.eligibility.config.EventEligibilityConfigService;
import com.dtached.registration.application.eligibility.config.ResolvedRule;
import com.dtached.registration.application.eligibility.config.exception.InvalidRuleValueException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Admin API surface for per-event eligibility overrides (issue #885 H.11).
 *
 * <p>ADMIN role passes unconditionally; non-admins need a live {@code ADMIN}-
 * scope {@code UserEventScope} grant on the event (same evaluator as the
 * checkin resolve queue).
 */
@RestController
@RequestMapping("/api/staff/events/{eventId}/eligibility-config")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN') or @staffPermissionEvaluator.hasEventScope(#eventId, 'ADMIN', authentication)")
@Slf4j
public class EventEligibilityConfigController {

    private final EventEligibilityConfigService service;
    private final UserService userService;

    @GetMapping("")
    public ResponseEntity<EligibilityConfigResponse> get(@PathVariable Long eventId) {
        Map<EligibilityRuleType, ResolvedRule> resolved = service.resolveForEvent(eventId);
        List<ResolvedRuleDto> rules = resolved.values().stream()
                .map(r -> new ResolvedRuleDto(r.ruleType(), r.enabled(), r.value(), r.overridden()))
                .toList();
        return ResponseEntity.ok(new EligibilityConfigResponse(eventId, rules));
    }

    @PostMapping("/{ruleType}")
    public ResponseEntity<EligibilityConfigRuleResponse> update(
            @PathVariable Long eventId,
            @PathVariable EligibilityRuleType ruleType,
            @Valid @RequestBody UpdateRuleRequest body,
            Authentication authentication
    ) {
        Long actorId = resolveActorId(authentication);
        EventEligibilityConfigService.UpdateRuleCommand cmd =
                new EventEligibilityConfigService.UpdateRuleCommand(
                        body.enabled(), body.value(), body.reason(), actorId);
        EventEligibilityConfig saved = service.update(eventId, ruleType, cmd);
        return ResponseEntity.ok(new EligibilityConfigRuleResponse(
                saved.getRuleType(),
                Boolean.TRUE.equals(saved.getEnabled()),
                saved.getValue(),
                true,
                saved.getUpdatedAt()
        ));
    }

    @GetMapping("/history")
    public ResponseEntity<EligibilityConfigHistoryResponse> history(
            @PathVariable Long eventId,
            Pageable pageable
    ) {
        Page<EventEligibilityConfigAudit> page = service.history(eventId, pageable);
        List<AuditEntryDto> results = page.getContent().stream()
                .map(a -> new AuditEntryDto(
                        a.getId(),
                        a.getRuleType(),
                        a.getOldEnabled(),
                        a.getNewEnabled(),
                        a.getOldValue(),
                        a.getNewValue(),
                        a.getReason(),
                        a.getChangedAt(),
                        a.getChangedByUserId()
                ))
                .toList();
        return ResponseEntity.ok(new EligibilityConfigHistoryResponse(
                results,
                page.getTotalElements(),
                page.getNumber(),
                page.getSize()
        ));
    }

    @ExceptionHandler(InvalidRuleValueException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidValue(InvalidRuleValueException ex) {
        return ResponseEntity.badRequest().body(Map.of(
                "error", "INVALID_RULE_VALUE",
                "message", ex.getMessage()
        ));
    }

    private Long resolveActorId(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) return null;
        try {
            User user = userService.findByEmail(authentication.getName());
            return user != null ? user.getId() : null;
        } catch (RuntimeException e) {
            log.debug("Could not resolve actor id from authentication: {}", e.getMessage());
            return null;
        }
    }
}
