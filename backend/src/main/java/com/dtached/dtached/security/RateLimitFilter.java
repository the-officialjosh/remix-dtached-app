package com.dtached.dtached.security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-IP rate limiter for sensitive endpoints using Bucket4j token-bucket algorithm.
 * Each IP+path combination gets its own bucket with configurable capacity and refill rate.
 */
@Component
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter implements Ordered {

    private static final int FILTER_ORDER = Ordered.HIGHEST_PRECEDENCE + 5;

    @Override
    public int getOrder() {
        return FILTER_ORDER;
    }

    /** path → {capacity, refill period in seconds} */
    private record RateConfig(int capacity, long periodSeconds) {}

    private static final Map<String, RateConfig> RATE_LIMITS = Map.ofEntries(
            // Auth endpoints
            Map.entry("/api/auth/login",                new RateConfig(5,  60)),
            Map.entry("/api/auth/register",             new RateConfig(5,  60)),
            Map.entry("/api/auth/2fa/authenticate",     new RateConfig(3,  60)),
            Map.entry("/api/auth/2fa/verify",           new RateConfig(3,  60)),
            Map.entry("/api/auth/forgot-password",      new RateConfig(3,  60)),
            Map.entry("/api/auth/reset-password",       new RateConfig(5,  60)),
            Map.entry("/api/auth/resend-confirmation",  new RateConfig(3,  60)),
            // Payment / signing endpoints
            Map.entry("/api/payments/checkout/team-entry",       new RateConfig(5, 60)),
            Map.entry("/api/payments/checkout/upgrade-package",  new RateConfig(5, 60)),
            Map.entry("/api/docusign/sign",                      new RateConfig(5, 60)),
            // Public endpoints prone to abuse
            Map.entry("/api/coach-applications/public", new RateConfig(3,  60)),
            Map.entry("/api/teams/join-by-tag",         new RateConfig(10, 60)),
            Map.entry("/api/uploads/image",             new RateConfig(10, 60))
    );

    /** key = "IP:path" → Bucket4j bucket */
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        // Only rate-limit POST requests to specific paths
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        RateConfig config = RATE_LIMITS.get(path);

        if (config == null) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = getClientIp(request);
        String key = clientIp + ":" + path;

        Bucket bucket = buckets.computeIfAbsent(key, k -> createBucket(config));

        if (bucket.tryConsume(1)) {
            filterChain.doFilter(request, response);
        } else {
            log.warn("🚫 RATE LIMIT exceeded: {} from IP {} (limit: {} per {}s)",
                    path, clientIp, config.capacity(), config.periodSeconds());

            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(config.periodSeconds()));
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
        }
    }

    private Bucket createBucket(RateConfig config) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(config.capacity())
                .refillGreedy(config.capacity(), Duration.ofSeconds(config.periodSeconds()))
                .build();
        return Bucket.builder().addLimit(limit).build();
    }

    private String getClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] ips = forwarded.split(",");
            // Use the last IP (set by the closest trusted proxy)
            return ips[ips.length - 1].trim();
        }
        return request.getRemoteAddr();
    }
}
