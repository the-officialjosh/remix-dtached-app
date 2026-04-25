package com.dtached.registration.application.eligibility.config.api;

import com.dtached.auth.application.service.UserService;
import com.dtached.registration.application.eligibility.config.EligibilityRuleType;
import com.dtached.registration.application.eligibility.config.EventEligibilityConfig;
import com.dtached.registration.application.eligibility.config.EventEligibilityConfigService;
import com.dtached.registration.application.eligibility.config.ResolvedRule;
import com.dtached.registration.application.eligibility.config.exception.InvalidRuleValueException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Standalone MockMvc tests for {@link EventEligibilityConfigController}
 * (issue #885 H.11). Same pattern as {@code CheckInResolveControllerTest}
 * — scope-based auth is covered in the StaffPermissionEvaluator suite.
 */
@ExtendWith(MockitoExtension.class)
class EventEligibilityConfigControllerTest {

    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("admin@dtached.com", null, List.of());

    private MockMvc mvc;
    private final ObjectMapper json = new ObjectMapper();

    @Mock EventEligibilityConfigService service;
    @Mock UserService userService;
    @InjectMocks EventEligibilityConfigController controller;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .build();
    }

    @Test
    void get_returnsMergedRules() throws Exception {
        when(service.resolveForEvent(1L)).thenReturn(Map.of(
                EligibilityRuleType.REQUIRE_PAYMENT,
                new ResolvedRule(EligibilityRuleType.REQUIRE_PAYMENT, false, null, true)
        ));

        mvc.perform(get("/api/staff/events/1/eligibility-config").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventId").value(1))
                .andExpect(jsonPath("$.rules[0].ruleType").value("REQUIRE_PAYMENT"))
                .andExpect(jsonPath("$.rules[0].enabled").value(false))
                .andExpect(jsonPath("$.rules[0].overridden").value(true));
    }

    @Test
    void update_happyPath_returnsSavedRule() throws Exception {
        EventEligibilityConfig saved = EventEligibilityConfig.builder()
                .id(1L).eventId(1L).ruleType(EligibilityRuleType.REQUIRE_PAYMENT)
                .enabled(false).build();
        when(service.update(eq(1L), eq(EligibilityRuleType.REQUIRE_PAYMENT), any())).thenReturn(saved);

        String body = json.writeValueAsString(Map.of(
                "enabled", false,
                "reason", "free clinic"
        ));
        mvc.perform(post("/api/staff/events/1/eligibility-config/REQUIRE_PAYMENT")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ruleType").value("REQUIRE_PAYMENT"))
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.overridden").value(true));
    }

    @Test
    void update_invalidValueType_returns400() throws Exception {
        when(service.update(eq(1L), eq(EligibilityRuleType.MIN_AGE), any()))
                .thenThrow(new InvalidRuleValueException("Rule MIN_AGE expects an integer value; got: yes"));

        String body = json.writeValueAsString(Map.of(
                "enabled", true,
                "value", "yes",
                "reason", "trying to break it"
        ));
        mvc.perform(post("/api/staff/events/1/eligibility-config/MIN_AGE")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_RULE_VALUE"));
    }

    @Test
    void update_missingReason_returns400() throws Exception {
        String body = json.writeValueAsString(Map.of("enabled", true));
        mvc.perform(post("/api/staff/events/1/eligibility-config/REQUIRE_PAYMENT")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }
}
