package com.dtached.security;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-IP rate limiter for sensitive endpoints using Bucket4j token-bucket algorithm.
 * Each IP+path combination gets its own bucket with configurable capacity and refill rate.
 *
 * <p>Paths are matched in insertion order. Exact paths are listed first; Ant-style wildcard
 * patterns (e.g. {@code /api/interests/**}) are listed after so they only fire when no
 * exact match is found first.</p>
 */
@Component
@Slf4j
public class RateLimitFilter extends OncePerRequestFilter implements Ordered {

    private static final int FILTER_ORDER = Ordered.HIGHEST_PRECEDENCE + 5;

    @Override
    public int getOrder() {
        return FILTER_ORDER;
    }

    /** path-or-Ant-pattern → {capacity, refill period in seconds} */
    private record RateConfig(int capacity, long periodSeconds) {}

    /**
     * Ordered map of path patterns to rate configs.
     * Insertion order matters: exact paths first, wildcards last.
     */
    private static final Map<String, RateConfig> RATE_LIMITS;

    static {
        Map<String, RateConfig> m = new LinkedHashMap<>();
        // ── Auth endpoints ──────────────────────────────────────────────────────
        m.put("/api/auth/login",               new RateConfig(5,  60));
        m.put("/api/auth/register",            new RateConfig(5,  60));
        m.put("/api/auth/2fa/authenticate",    new RateConfig(3,  60));
        m.put("/api/auth/2fa/verify",          new RateConfig(3,  60));
        m.put("/api/auth/forgot-password",     new RateConfig(3,  60));
        m.put("/api/auth/reset-password",      new RateConfig(5,  60));
        m.put("/api/auth/resend-confirmation", new RateConfig(3,  60));

        // ── Payment / signing endpoints ─────────────────────────────────────────
        m.put("/api/payments/checkout/team-entry",      new RateConfig(5,  60));
        m.put("/api/payments/checkout/upgrade-package", new RateConfig(5,  60));
        m.put("/api/docusign/sign",                     new RateConfig(5,  60));

        // ── Public endpoints prone to abuse ─────────────────────────────────────
        m.put("/api/coach-applications/public", new RateConfig(3,  60));
        m.put("/api/teams/join-by-tag",         new RateConfig(10, 60));
        m.put("/api/uploads/image",             new RateConfig(10, 60));

        // ── Entity-creating POST endpoints (authenticated, moderate limit) ───────
        m.put("/api/coach-applications",       new RateConfig(15, 60));
        m.put("/api/transfers",                new RateConfig(15, 60));
        m.put("/api/players/confirm-jersey",   new RateConfig(15, 60));
        m.put("/api/players/verify",           new RateConfig(10, 60));
        m.put("/api/players/register",         new RateConfig(5,  60));

        // ── Wildcard patterns for parameterised interest endpoints ───────────────
        m.put("/api/interests/team/*/player/*", new RateConfig(15, 60));
        m.put("/api/interests/player/team/*",   new RateConfig(15, 60));

        RATE_LIMITS = m;
    }

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    /** key = "IP:matchedPattern" → Bucket4j bucket */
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
        String matchedPattern = findMatchingPattern(path);

        if (matchedPattern == null) {
            filterChain.doFilter(request, response);
            return;
        }

        RateConfig config = RATE_LIMITS.get(matchedPattern);
        String clientIp = getClientIp(request);
        // Bucket key uses the matched pattern (not the raw URI) so that
        // /api/interests/team/1/player/5 and /api/interests/team/1/player/9
        // share the same per-IP bucket for that pattern family.
        String key = clientIp + ":" + matchedPattern;

        Bucket bucket = buckets.computeIfAbsent(key, k -> createBucket(config));

        if (bucket.tryConsume(1)) {
            filterChain.doFilter(request, response);
        } else {
            log.warn("Rate limit exceeded: {} (pattern: {}) from IP {} (limit: {}/{}s)",
                    path, matchedPattern, clientIp, config.capacity(), config.periodSeconds());

            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(config.periodSeconds()));
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
        }
    }

    /**
     * Returns the first pattern in {@link #RATE_LIMITS} that matches {@code uri},
     * or {@code null} if none match. Exact patterns always beat wildcards because
     * they are inserted first.
     */
    String findMatchingPattern(String uri) {
        for (String pattern : RATE_LIMITS.keySet()) {
            if (PATH_MATCHER.match(pattern, uri)) {
                return pattern;
            }
        }
        return null;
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
