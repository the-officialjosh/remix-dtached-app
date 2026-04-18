package com.dtached.auth.application.facade.validator;

import com.yubico.webauthn.CredentialRepository;
import com.yubico.webauthn.RelyingParty;
import com.yubico.webauthn.data.RelyingPartyIdentity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Set;

/**
 * Builds the {@link RelyingParty} bean consumed by the WebAuthn registration
 * and assertion flows.
 *
 * <p>Configured from {@code app.webauthn.*} properties:
 * <ul>
 *   <li>{@code rp-id} — the effective RP ID (eTLD+1 or a registrable suffix,
 *       e.g. {@code dtached.com} or {@code localhost} in dev). MUST match
 *       the browser's origin's effective domain or ceremonies fail.</li>
 *   <li>{@code rp-name} — human-readable name shown by some authenticators.</li>
 *   <li>{@code origins} — comma-separated list of allowed origins. In prod
 *       this is the public frontend URL; in dev we allow localhost variants.
 *       Falls back to the legacy single {@code origin} property.</li>
 * </ul>
 *
 * <p>Cryptographic signature verification, origin checking, RP-ID hash
 * checking, and sign-counter replay detection are ALL enforced by the
 * {@link RelyingParty}. Do not add parallel hand-rolled checks elsewhere.
 */
@Configuration
public class WebAuthnRelyingPartyConfig {

    @Value("${app.webauthn.rp-id:localhost}")
    private String rpId;

    @Value("${app.webauthn.rp-name:Dtached}")
    private String rpName;

    @Value("${app.webauthn.origins:${app.webauthn.origin:http://localhost:5173}}")
    private List<String> origins;

    @Bean
    public RelyingParty relyingParty(CredentialRepository credentialRepository) {
        RelyingPartyIdentity identity = RelyingPartyIdentity.builder()
                .id(rpId)
                .name(rpName)
                .build();

        return RelyingParty.builder()
                .identity(identity)
                .credentialRepository(credentialRepository)
                .origins(Set.copyOf(origins))
                // Allow ports in origins so http://localhost:5173 works in dev;
                // harmless in prod because allowed origins are explicit.
                .allowOriginPort(true)
                .validateSignatureCounter(true)
                .build();
    }
}
