package com.dtached.service;

import com.dtached.auth.facade.validator.WebAuthnChallengeStore;
import com.dtached.model.User;
import com.dtached.model.UserCredential;
import com.dtached.repository.UserCredentialRepository;
import com.dtached.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Owns the non-login WebAuthn flows: registration begin/finish, list, delete,
 * and the authentication challenge issuer. Login {@code finish} is handled by
 * the {@link com.dtached.auth.facade.AuthenticationFacade} via
 * {@link com.dtached.auth.facade.validator.WebAuthnValidator}.
 *
 * <p>The challenge store is now a standalone {@link WebAuthnChallengeStore}
 * bean so both this service and the validator share eviction/TTL policy.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WebAuthnService {

    private final UserCredentialRepository credentialRepository;
    private final UserRepository userRepository;
    private final WebAuthnChallengeStore challengeStore;

    @Value("${app.webauthn.rp-id:localhost}")
    private String rpId;

    @Value("${app.webauthn.rp-name:Dtached}")
    private String rpName;

    @Value("${app.webauthn.origin:http://localhost:5173}")
    private String origin;

    /**
     * Begin passkey registration — return options for navigator.credentials.create()
     */
    public Map<String, Object> beginRegistration(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        String challengeB64 = challengeStore.newChallenge();
        challengeStore.storeRegistrationChallenge(email, challengeB64, user.getId());

        List<Map<String, Object>> excludeCredentials = credentialRepository.findByUserId(user.getId()).stream()
                .map(c -> Map.<String, Object>of(
                        "type", "public-key",
                        "id", c.getCredentialId()
                ))
                .toList();

        Map<String, Object> options = new LinkedHashMap<>();
        options.put("challenge", challengeB64);
        options.put("rp", Map.of("name", rpName, "id", rpId));
        options.put("user", Map.of(
                "id", Base64.getUrlEncoder().withoutPadding().encodeToString(user.getId().toString().getBytes()),
                "name", email,
                "displayName", user.getFirstName() + " " + user.getLastName()
        ));
        options.put("pubKeyCredParams", List.of(
                Map.of("type", "public-key", "alg", -7),   // ES256
                Map.of("type", "public-key", "alg", -257)  // RS256
        ));
        options.put("timeout", 60000);
        options.put("attestation", "none");
        options.put("authenticatorSelection", Map.of(
                "authenticatorAttachment", "platform",
                "requireResidentKey", true,
                "residentKey", "required",
                "userVerification", "required"
        ));
        if (!excludeCredentials.isEmpty()) {
            options.put("excludeCredentials", excludeCredentials);
        }

        return options;
    }

    /**
     * Complete passkey registration — store the credential.
     */
    @Transactional
    public boolean finishRegistration(String email, Map<String, Object> credential) {
        Optional<WebAuthnChallengeStore.ChallengeData> challengeData =
                challengeStore.consumeRegistrationChallenge(email);
        if (challengeData.isEmpty()) {
            throw new RuntimeException("No pending registration challenge");
        }

        String credentialId = (String) credential.get("id");
        String publicKey = (String) credential.getOrDefault("publicKey", "");
        String displayName = (String) credential.getOrDefault("displayName", "Passkey");

        if (credentialId == null || credentialId.isBlank()) {
            throw new RuntimeException("Invalid credential");
        }

        UserCredential cred = UserCredential.builder()
                .userId(challengeData.get().userId())
                .credentialId(credentialId)
                .publicKey(publicKey)
                .signCount(0L)
                .displayName(displayName)
                .build();

        credentialRepository.save(cred);
        log.info("Passkey registered for user #{}: {}", challengeData.get().userId(), displayName);
        return true;
    }

    /**
     * Begin passkey authentication — return options for navigator.credentials.get()
     *
     * <p>Login {@code finish} is handled by the facade via WebAuthnCredential
     * — this endpoint only issues the challenge that the validator later
     * consumes.
     */
    public Map<String, Object> beginAuthentication() {
        String challengeB64 = challengeStore.newChallenge();
        challengeStore.storeAuthenticationChallenge(challengeB64);

        Map<String, Object> options = new LinkedHashMap<>();
        options.put("challenge", challengeB64);
        options.put("rpId", rpId);
        options.put("timeout", 60000);
        options.put("userVerification", "required");
        options.put("allowCredentials", List.of());

        return options;
    }

    /**
     * List registered passkeys for a user.
     */
    public List<Map<String, Object>> listCredentials(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        return credentialRepository.findByUserId(user.getId()).stream()
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("displayName", c.getDisplayName());
                    m.put("createdAt", c.getCreatedAt().toString());
                    return m;
                })
                .toList();
    }

    /**
     * Delete a passkey.
     */
    @Transactional
    public void deleteCredential(String email, Long credentialId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        credentialRepository.deleteByIdAndUserId(credentialId, user.getId());
        log.info("Passkey #{} deleted for user: {}", credentialId, email);
    }
}
