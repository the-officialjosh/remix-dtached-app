/**
 * Bridge layer between RFC D's sealed-type auth facade and Spring Security's
 * framework primitives (RFC E Phase 1+).
 *
 * <p>Sub-packages:
 * <ul>
 *   <li>{@code token/} — custom {@link org.springframework.security.core.Authentication}
 *       subclasses carrying per-credential context.</li>
 *   <li>{@code provider/} — {@link org.springframework.security.authentication.AuthenticationProvider}
 *       beans wrapping the RFC D {@code CredentialValidator}s.</li>
 *   <li>{@code jwt/} — Nimbus-based {@link org.springframework.security.oauth2.jwt.JwtEncoder}
 *       and {@link org.springframework.security.oauth2.jwt.JwtDecoder} plus purpose-claim
 *       validators preserving the RFC D access/pending-auth boundary.</li>
 *   <li>{@code events/} — {@code @EventListener}s for lockout and login tracking,
 *       driven by Spring Security's {@link org.springframework.security.authentication.event}
 *       family.</li>
 * </ul>
 *
 * <p>Goal: preserve the RFC D surface ({@code AuthenticationFacade}, sealed
 * {@code AuthCredential}/{@code AuthResult}) while the under-belly converges
 * on Spring Security framework primitives — reducing hand-rolled code that
 * can harbour security bugs (see the RFC D / PR #358 WebAuthn gap for the
 * motivating example).
 */
package com.dtached.auth.spring;
