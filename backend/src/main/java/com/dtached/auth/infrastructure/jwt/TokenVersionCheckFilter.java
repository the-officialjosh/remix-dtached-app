package com.dtached.auth.infrastructure.jwt;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Spring-Security-compatible port of the tokenVersion check that used to
 * live in {@code JwtAuthFilter} lines 61-71.
 *
 * <p>Called after {@code BearerTokenAuthenticationFilter} has established
 * a {@link JwtAuthenticationToken} in the {@code SecurityContext}. Looks up
 * the DB user by email (the {@code sub} claim) and compares the JWT's
 * {@code tv} claim to the user's current {@code tokenVersion}. A mismatch
 * means the user invoked {@code POST /api/auth/revoke-sessions} (bumping
 * their tokenVersion) — pre-existing tokens are effectively expired.
 *
 * <p>On mismatch: clear the {@link SecurityContextHolder} so downstream
 * {@code .authenticated()} matchers produce 401 via the normal
 * {@code AuthenticationEntryPoint}. Does NOT short-circuit the chain —
 * public endpoints on the same request still resolve.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TokenVersionCheckFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwtAuth)) {
            filterChain.doFilter(request, response);
            return;
        }

        Jwt jwt = jwtAuth.getToken();
        String email = jwt.getSubject();
        int jwtTv = extractTokenVersion(jwt);

        Optional<User> maybeUser = userRepository.findByEmail(email);
        if (maybeUser.isEmpty()) {
            log.warn("JWT rejected for {}: no user record (uri={})", email, request.getRequestURI());
            SecurityContextHolder.clearContext();
            filterChain.doFilter(request, response);
            return;
        }
        User user = maybeUser.get();
        int dbTv = user.getTokenVersion() != null ? user.getTokenVersion() : 0;

        if (jwtTv != dbTv) {
            log.warn("JWT rejected for {}: tokenVersion mismatch (jwt={}, db={}, uri={})",
                    email, jwtTv, dbTv, request.getRequestURI());
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    /** Extract {@code tv} claim as int, defaulting legacy tokens to 0. */
    private static int extractTokenVersion(Jwt jwt) {
        Object raw = jwt.getClaims().get("tv");
        if (raw == null) {
            return 0;
        }
        if (raw instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(raw.toString());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
