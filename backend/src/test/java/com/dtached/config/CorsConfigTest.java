package com.dtached.config;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CorsConfigTest {

    private CorsConfig newConfig() {
        CorsConfig cfg = new CorsConfig();
        ReflectionTestUtils.setField(cfg, "allowedOrigins", List.of("http://localhost:5173"));
        return cfg;
    }

    private CorsConfiguration apiConfig() {
        UrlBasedCorsConfigurationSource source =
                (UrlBasedCorsConfigurationSource) newConfig().corsConfigurationSource();
        return source.getCorsConfigurations().get("/api/**");
    }

    @Test
    void allowsPatchMethod() {
        // Regression for #610 — browser PATCH preflight was 403 because PATCH
        // was missing from the allow-list.
        assertThat(apiConfig().getAllowedMethods()).contains("PATCH");
    }

    @Test
    void staffCanSendRetrySafeScoresFromTheWebOrigin() {
        assertThat(apiConfig().checkHeaders(List.of("authorization", "content-type", "idempotency-key")))
                .containsExactlyInAnyOrder("authorization", "content-type", "idempotency-key");
    }

    @Test
    void allowsStandardMutatingMethods() {
        assertThat(apiConfig().getAllowedMethods())
                .containsExactlyInAnyOrder("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
    }
}
