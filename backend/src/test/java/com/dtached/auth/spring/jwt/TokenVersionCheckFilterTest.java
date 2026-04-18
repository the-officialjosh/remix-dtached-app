package com.dtached.auth.infrastructure.jwt;

import com.dtached.auth.domain.entity.User;
import com.dtached.auth.infrastructure.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for {@link TokenVersionCheckFilter}.
 *
 * <p>Ported from the legacy {@code JwtAuthFilter} tokenVersion branch — the
 * security property under test is: if a user bumps their tokenVersion (via
 * the "revoke all sessions" endpoint), existing JWTs minted under the old
 * version stop authenticating on the next request.
 */
@ExtendWith(MockitoExtension.class)
class TokenVersionCheckFilterTest {

    @Mock private UserRepository userRepository;
    @Mock private HttpServletRequest request;
    @Mock private HttpServletResponse response;
    @Mock private FilterChain filterChain;

    private TokenVersionCheckFilter filter;

    @BeforeEach
    void setUp() {
        filter = new TokenVersionCheckFilter(userRepository);
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private Jwt jwtWith(String subject, int tokenVersion) {
        return Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .subject(subject)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claims(c -> c.putAll(Map.of("sub", subject, "tv", tokenVersion)))
                .build();
    }

    private JwtAuthenticationToken jwtAuthToken(Jwt jwt) {
        return new JwtAuthenticationToken(jwt,
                List.of(new SimpleGrantedAuthority("ROLE_PLAYER")),
                jwt.getSubject());
    }

    @Test
    @DisplayName("No authentication — filter passes through unchanged")
    void noAuthPassesThrough() throws Exception {
        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("Non-JWT authentication — filter is a no-op")
    void nonJwtAuthPassesThrough() throws Exception {
        var other = new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                "user@test.com", null, List.of(new SimpleGrantedAuthority("ROLE_PLAYER")));
        SecurityContextHolder.getContext().setAuthentication(other);

        filter.doFilterInternal(request, response, filterChain);

        verify(filterChain).doFilter(request, response);
        assertSame(other, SecurityContextHolder.getContext().getAuthentication(),
                "Non-JWT auth must not be touched — only JWT bearer needs revocation check");
    }

    @Test
    @DisplayName("JWT with matching tokenVersion — authentication stays intact")
    void matchingTokenVersionPreservesAuth() throws Exception {
        Jwt jwt = jwtWith("u@test.com", 5);
        SecurityContextHolder.getContext().setAuthentication(jwtAuthToken(jwt));

        User user = User.builder().email("u@test.com").tokenVersion(5).build();
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(user));

        filter.doFilterInternal(request, response, filterChain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("JWT tv mismatch — SecurityContext CLEARED (revocation honoured)")
    void mismatchedTokenVersionClearsContext() throws Exception {
        Jwt jwt = jwtWith("u@test.com", 1);
        SecurityContextHolder.getContext().setAuthentication(jwtAuthToken(jwt));

        User user = User.builder().email("u@test.com").tokenVersion(2).build();
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(user));

        filter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication(),
                "After revoke-sessions bumped tokenVersion, the old JWT must not "
                        + "authenticate this request. SecurityContext must be cleared.");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("JWT for unknown user — SecurityContext cleared")
    void unknownUserClearsContext() throws Exception {
        Jwt jwt = jwtWith("ghost@test.com", 0);
        SecurityContextHolder.getContext().setAuthentication(jwtAuthToken(jwt));
        when(userRepository.findByEmail("ghost@test.com")).thenReturn(Optional.empty());

        filter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Legacy JWT with no tv claim — treated as tv=0 (pre-RFC-E tokens default to version 0)")
    void legacyJwtWithoutTvClaimTreatedAsZero() throws Exception {
        Jwt jwt = Jwt.withTokenValue("t")
                .header("alg", "HS256")
                .subject("u@test.com")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claims(c -> c.put("sub", "u@test.com"))
                .build();
        SecurityContextHolder.getContext().setAuthentication(jwtAuthToken(jwt));

        User user = User.builder().email("u@test.com").tokenVersion(0).build();
        when(userRepository.findByEmail("u@test.com")).thenReturn(Optional.of(user));

        filter.doFilterInternal(request, response, filterChain);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication(),
                "Legacy tokens without a tv claim default to 0 — must match "
                        + "a freshly-created user's tokenVersion.");
    }
}
