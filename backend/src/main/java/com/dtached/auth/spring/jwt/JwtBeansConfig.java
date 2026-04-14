package com.dtached.auth.spring.jwt;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Collections;

/**
 * Wires the Nimbus-based JWT encoder/decoder used by Spring Security's
 * oauth2 resource server (RFC E Phase 1).
 *
 * <p>Uses the SAME HS256 secret as the legacy {@code JwtService} so that
 * tokens issued either side of the migration validate transparently.
 * Legacy tokens are covered by {@link com.dtached.auth.spring.jwt
 * .JwtDecoderCompatibilityTest}.
 *
 * <p>Three beans exported:
 * <ul>
 *   <li>{@link JwtDecoder} — validates incoming Bearer access tokens, with
 *       the default OAuth2 validators (exp/nbf) PLUS {@link PurposeClaimValidator}
 *       so pending-auth tokens can never establish a security context.</li>
 *   <li>{@link JwtEncoder} — used by {@code DtachedJwtEncoder} to issue
 *       access + pending-auth tokens with the legacy claim shape.</li>
 *   <li>{@link JwtAuthenticationConverter} — maps the JWT's {@code role} claim
 *       to a {@code ROLE_<ROLE>} Spring authority; principal is the {@code sub}
 *       claim, matching what {@code CustomUserDetailsService} stores.</li>
 * </ul>
 */
@Configuration
public class JwtBeansConfig {

    private final SecretKey signingKey;
    private final MacAlgorithm macAlgorithm;

    public JwtBeansConfig(@Value("${app.jwt.secret}") String secret) {
        byte[] secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.macAlgorithm = selectMacAlgorithm(secretBytes.length);
        // SecretKeySpec algorithm name must match the JWS alg (HmacSHA256 / 384 / 512)
        this.signingKey = new SecretKeySpec(secretBytes, macAlgorithm.getName().replace("HS", "HmacSHA"));
    }

    /**
     * Access-token decoder — rejects anything that isn't a clean HS{256|384|512}
     * access token per the RFC D purpose-claim boundary. The algorithm is
     * selected from the secret's byte length to match JJWT's
     * {@code Keys.hmacShaKeyFor(byte[])} behaviour byte-for-byte:
     * <ul>
     *   <li>&lt; 48 bytes → HS256</li>
     *   <li>48–63 bytes → HS384</li>
     *   <li>≥ 64 bytes  → HS512</li>
     * </ul>
     */
    @Bean
    @Primary
    public JwtDecoder jwtDecoder() {
        return buildAccessTokenDecoder(signingKey, macAlgorithm);
    }

    /**
     * Pending-auth (2FA step-up) decoder — rejects anything except a
     * token with {@code purpose=pending_auth}. Injected into
     * {@link com.dtached.auth.facade.validator.TotpValidator} via
     * {@link Qualifier} so the 2FA endpoint cannot be driven by an
     * access token even if one somehow reaches that code path.
     *
     * <p>Separate from the primary {@link #jwtDecoder()} bean because the
     * two have opposite purpose-claim policies; merging them would force
     * the resource-server filter to accept pending-auth tokens, which is
     * exactly the bypass we want to prevent.
     */
    @Bean
    @Qualifier("pendingAuthJwtDecoder")
    public JwtDecoder pendingAuthJwtDecoder() {
        return buildPendingAuthDecoder(signingKey, macAlgorithm);
    }

    static NimbusJwtDecoder buildPendingAuthDecoder(SecretKey key, MacAlgorithm algorithm) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(algorithm)
                .build();
        OAuth2TokenValidator<Jwt> validators = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(),
                new PendingAuthPurposeValidator()
        );
        decoder.setJwtValidator(validators);
        return decoder;
    }

    /**
     * Package-private factory reused by {@link JwtDecoderCompatibilityTest}
     * so the wiring stays identical between production and the test harness.
     */
    static NimbusJwtDecoder buildAccessTokenDecoder(SecretKey key) {
        // Default variant — used by tests that know the key was created with an
        // explicit HmacSHA256/384/512 algorithm name. Picks the matching
        // MacAlgorithm from the SecretKey's own algorithm property.
        MacAlgorithm alg = switch (key.getAlgorithm()) {
            case "HmacSHA384" -> MacAlgorithm.HS384;
            case "HmacSHA512" -> MacAlgorithm.HS512;
            default -> MacAlgorithm.HS256;
        };
        return buildAccessTokenDecoder(key, alg);
    }

    static NimbusJwtDecoder buildAccessTokenDecoder(SecretKey key, MacAlgorithm algorithm) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(algorithm)
                .build();
        OAuth2TokenValidator<Jwt> validators = new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefault(),
                new PurposeClaimValidator()
        );
        decoder.setJwtValidator(validators);
        return decoder;
    }

    /**
     * Symmetric-key encoder shared by the {@code DtachedJwtEncoder}. Same key
     * as the decoder so a round-trip issue-then-validate is byte-compatible.
     */
    @Bean
    public JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(signingKey));
    }

    /**
     * Exposes the chosen MAC algorithm so {@code DtachedJwtEncoder} stamps the
     * same {@code alg} header JJWT would have.
     */
    @Bean
    public MacAlgorithm jwtMacAlgorithm() {
        return macAlgorithm;
    }

    /**
     * Mirror JJWT's {@code Keys.hmacShaKeyFor(byte[])} selection — see
     * {@code io.jsonwebtoken.security.Keys} source. Using a different
     * algorithm here would break backward compatibility with tokens issued
     * pre-migration (the decoder would refuse the {@code alg} header).
     */
    static MacAlgorithm selectMacAlgorithm(int secretByteLength) {
        if (secretByteLength >= 64) return MacAlgorithm.HS512;
        if (secretByteLength >= 48) return MacAlgorithm.HS384;
        return MacAlgorithm.HS256;
    }

    /**
     * Principal=sub, authorities from {@code role} claim → {@code ROLE_<ROLE>}.
     *
     * <p>The default {@link JwtGrantedAuthoritiesConverter} expects scope/scp
     * claims; we need a one-role-per-user mapping instead, so we convert
     * the scalar {@code role} claim ourselves.
     */
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setPrincipalClaimName("sub");
        converter.setJwtGrantedAuthoritiesConverter(new DtachedRoleClaimAuthoritiesConverter());
        return converter;
    }

    /**
     * Extracts a single {@code ROLE_<value>} authority from the {@code role}
     * claim, or no authority when the claim is absent (user hasn't selected a
     * role yet — same contract as {@code CustomUserDetailsService}).
     */
    static class DtachedRoleClaimAuthoritiesConverter
            implements Converter<Jwt, Collection<GrantedAuthority>> {

        @Override
        public Collection<GrantedAuthority> convert(Jwt jwt) {
            Object role = jwt.getClaims().get("role");
            if (role == null || role.toString().isBlank()) {
                return Collections.emptyList();
            }
            return Collections.singleton(new SimpleGrantedAuthority("ROLE_" + role));
        }
    }

    // Suppress unused-lambda warning on the bridge token converter stub
    @SuppressWarnings("unused")
    private static AbstractAuthenticationToken stubForSuppress() {
        return null;
    }
}
