package com.dtached.auth.infrastructure.jwt;

import com.dtached.auth.application.service.LastActiveTracker;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bumps {@code users.last_active_at} for the authenticated principal on every
 * request that resolves to a {@link JwtAuthenticationToken} (#648).
 *
 * <p>Throttled to one write per email per {@link #MIN_INTERVAL} via an
 * in-memory cache so we are not hammering the DB on every poll/heartbeat.
 * The write is delegated to {@link LastActiveTracker} (a separate @Transactional
 * bean) because Spring's proxy-based @Transactional interception does not apply
 * to self-invocations inside a filter. Failures are swallowed so this audit-style
 * bookkeeping write never fails the caller's request.
 *
 * <p>Runs AFTER {@code TokenVersionCheckFilter} so revoked tokens never reach
 * here — {@code SecurityContextHolder} is already cleared for them.
 *
 * <p>Threshold for "online" lives on the frontend (currently 2 min); this
 * filter only records the timestamp.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class LastActiveAtFilter extends OncePerRequestFilter {

    private static final Duration MIN_INTERVAL = Duration.ofSeconds(30);

    private final LastActiveTracker lastActiveTracker;

    private final Map<String, Instant> lastWritten = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        filterChain.doFilter(request, response);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwtAuth)) {
            return;
        }

        String email = jwtAuth.getToken().getSubject();
        if (email == null || email.isBlank()) {
            return;
        }

        Instant now = Instant.now();
        Instant prev = lastWritten.get(email);
        if (prev != null && now.isBefore(prev.plus(MIN_INTERVAL))) {
            return;
        }
        lastWritten.put(email, now);

        try {
            lastActiveTracker.touch(email, LocalDateTime.now());
        } catch (Exception e) {
            log.warn("Failed to bump last_active_at for {}: {}", email, e.getMessage());
        }
    }
}
