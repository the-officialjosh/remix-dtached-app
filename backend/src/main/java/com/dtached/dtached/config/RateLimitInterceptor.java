package com.dtached.dtached.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * In-memory sliding-window rate limiter.
 * Tracks request timestamps per client IP + endpoint and rejects with 429
 * when the limit is exceeded within the window.
 */
@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    /** Key = "IP|path", Value = deque of epoch-ms timestamps */
    private final Map<String, Deque<Long>> requestLog = new ConcurrentHashMap<>();

    /** Configurable limits per path prefix: maxRequests within windowMs */
    public record Limit(int maxRequests, long windowMs) {}

    private static final Map<String, Limit> PATH_LIMITS = Map.of(
        "/api/auth/register",         new Limit(5,  60_000),   // 5 per minute
        "/api/auth/login",            new Limit(10, 60_000),   // 10 per minute
        "/api/auth/forgot-password",  new Limit(3,  60_000),   // 3 per minute
        "/api/auth/reset-password",   new Limit(5,  60_000),   // 5 per minute
        "/api/auth/resend-confirmation", new Limit(3, 60_000), // 3 per minute
        "/api/coach-applications",    new Limit(3,  60_000),   // 3 per minute
        "/api/teams/join-by-tag",     new Limit(10, 60_000),   // 10 per minute
        "/api/uploads/photos",        new Limit(10, 60_000)    // 10 per minute
    );

    public RateLimitInterceptor() {
        // Cleanup stale entries every 5 minutes to prevent memory leaks
        Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "rate-limit-cleanup");
            t.setDaemon(true);
            return t;
        }).scheduleAtFixedRate(this::cleanup, 5, 5, TimeUnit.MINUTES);
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String path = request.getRequestURI();
        String method = request.getMethod();

        // Only rate-limit POST endpoints (mutations)
        if (!"POST".equalsIgnoreCase(method) && !"PUT".equalsIgnoreCase(method)) {
            return true;
        }

        // Find matching limit
        Limit limit = null;
        for (var entry : PATH_LIMITS.entrySet()) {
            if (path.startsWith(entry.getKey())) {
                limit = entry.getValue();
                break;
            }
        }
        if (limit == null) return true; // No limit configured for this path

        String clientIp = getClientIp(request);
        String key = clientIp + "|" + path;
        long now = System.currentTimeMillis();
        long windowStart = now - limit.windowMs();

        Deque<Long> timestamps = requestLog.computeIfAbsent(key, k -> new ConcurrentLinkedDeque<>());

        // Remove expired entries
        while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
            timestamps.pollFirst();
        }

        if (timestamps.size() >= limit.maxRequests()) {
            // Rate limit exceeded
            long oldestInWindow = timestamps.peekFirst();
            long retryAfterMs = limit.windowMs() - (now - oldestInWindow);
            int retryAfterSecs = Math.max(1, (int) Math.ceil(retryAfterMs / 1000.0));

            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(retryAfterSecs));
            response.setContentType("application/json");
            response.getWriter().write(
                "{\"error\":\"Too many requests\",\"message\":\"Rate limit exceeded. Try again in " +
                retryAfterSecs + " seconds.\",\"retryAfter\":" + retryAfterSecs + "}"
            );
            return false;
        }

        timestamps.addLast(now);
        return true;
    }

    private String getClientIp(HttpServletRequest request) {
        // Check common proxy headers
        String ip = request.getHeader("X-Forwarded-For");
        if (ip != null && !ip.isEmpty()) {
            return ip.split(",")[0].trim(); // First IP in chain is the client
        }
        ip = request.getHeader("X-Real-IP");
        if (ip != null && !ip.isEmpty()) {
            return ip;
        }
        return request.getRemoteAddr();
    }

    private void cleanup() {
        long cutoff = System.currentTimeMillis() - 120_000; // 2 minutes ago
        Iterator<Map.Entry<String, Deque<Long>>> it = requestLog.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Deque<Long>> entry = it.next();
            Deque<Long> timestamps = entry.getValue();
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.isEmpty()) {
                it.remove();
            }
        }
    }
}
