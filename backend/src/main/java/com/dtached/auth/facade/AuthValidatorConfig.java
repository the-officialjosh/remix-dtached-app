package com.dtached.auth.facade;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Builds the validator registry consumed by {@link AuthenticationFacade}.
 *
 * <p>The facade dispatches by looking up a {@link CredentialValidator}
 * keyed on the runtime class of the incoming {@link AuthCredential}.
 * Spring collects every {@code @Component} implementing the SPI into the
 * injected list; this config indexes that list by {@code supports()} into
 * an unmodifiable map.
 *
 * <p>Adding a 5th auth mode (e.g. SAML, magic-link) is a zero-edit
 * operation on this file — drop the new validator bean into the
 * {@code validator} package and it joins the registry automatically.
 */
@Configuration
public class AuthValidatorConfig {

    @Bean
    public Map<Class<? extends AuthCredential>, CredentialValidator<? extends AuthCredential>> validatorRegistry(
            List<CredentialValidator<? extends AuthCredential>> validators
    ) {
        return validators.stream().collect(Collectors.toUnmodifiableMap(
                CredentialValidator::supports,
                v -> v
        ));
    }
}
