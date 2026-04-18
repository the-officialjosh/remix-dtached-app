package com.dtached.auth.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Crypto primitives kept separate from {@link SecurityConfig} so the
 * password-encoder bean can be wired without dragging the full security
 * filter-chain / AuthenticationManager dependency graph along with it.
 *
 * <p>When the encoder lived on {@code SecurityConfig}, Spring resolved a
 * cycle of {@code SecurityConfig → AuthenticationManager → PasswordAuthenticationProvider
 * → PasswordValidator → PasswordEncoder → SecurityConfig}. Pulling the encoder
 * into its own configuration class breaks the cycle without introducing
 * {@code @Lazy} or {@link org.springframework.beans.factory.ObjectProvider}.
 */
@Configuration
public class CryptoConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
