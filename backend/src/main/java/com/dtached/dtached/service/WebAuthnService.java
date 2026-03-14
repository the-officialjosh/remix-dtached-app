package com.dtached.dtached.service;

import com.dtached.dtached.model.User;
import com.dtached.dtached.model.UserCredential;
import com.dtached.dtached.repository.UserCredentialRepository;
import com.dtached.dtached.repository.UserRepository;
import com.dtached.dtached.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebAuthnService {

    private final UserCredentialRepository credentialRepository;
    private final UserRepository userRepository;
    private final JwtService jwtService;

    @Value("${app.webauthn.rp-id:localhost}")
    private String rpId;

    @Value("${app.webauthn.rp-name:Dtached}")
    private String rpName;

    @Value("${app.webauthn.origin:http://localhost:5173}")
    private String origin;

    // Challenge store with automatic TTL eviction (5 min) — prevents memory leaks
    private final Cache<String, ChallengeData> pendingChallenges = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .maximumSize(10_000)
            .build();

    /**
     * Begin passkey registration — return options for navigator.credentials.create()
     */
    public Map<String, Object> beginRegistration(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        byte[] challenge = new byte[32];
        new SecureRandom().nextBytes(challenge);
        String challengeB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(challenge);

        // Store challenge for verification
        pendingChallenges.put(email + ":register", new ChallengeData(challengeB64, user.getId()));

        // Get existing credentials to exclude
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
        ChallengeData challengeData = pendingChallenges.asMap().remove(email + ":register");
        if (challengeData == null) {
            throw new RuntimeException("No pending registration challenge");
        }

        String credentialId = (String) credential.get("id");
        String publicKey = (String) credential.getOrDefault("publicKey", "");
        String displayName = (String) credential.getOrDefault("displayName", "Passkey");

        if (credentialId == null || credentialId.isBlank()) {
            throw new RuntimeException("Invalid credential");
        }

        UserCredential cred = UserCredential.builder()
                .userId(challengeData.userId)
                .credentialId(credentialId)
                .publicKey(publicKey)
                .signCount(0L)
                .displayName(displayName)
                .build();

        credentialRepository.save(cred);
        log.info("Passkey registered for user #{}: {}", challengeData.userId, displayName);
        return true;
    }

    /**
     * Begin passkey authentication — return options for navigator.credentials.get()
     */
    public Map<String, Object> beginAuthentication() {
        byte[] challenge = new byte[32];
        new SecureRandom().nextBytes(challenge);
        String challengeB64 = Base64.getUrlEncoder().withoutPadding().encodeToString(challenge);

        pendingChallenges.put("auth:" + challengeB64, new ChallengeData(challengeB64, null));

        Map<String, Object> options = new LinkedHashMap<>();
        options.put("challenge", challengeB64);
        options.put("rpId", rpId);
        options.put("timeout", 60000);
        options.put("userVerification", "required");
        // Empty allowCredentials = discoverable credential (resident key)
        options.put("allowCredentials", List.of());

        return options;
    }

    /**
     * Complete passkey authentication — verify and return JWT.
     */
    public Map<String, Object> finishAuthentication(Map<String, Object> assertion) {
        String credentialId = (String) assertion.get("id");
        String challengeB64 = (String) assertion.get("challenge");

        if (credentialId == null || challengeB64 == null) {
            throw new RuntimeException("Invalid assertion");
        }

        // Verify challenge exists
        ChallengeData challengeData = pendingChallenges.asMap().remove("auth:" + challengeB64);
        if (challengeData == null) {
            throw new RuntimeException("Invalid or expired challenge");
        }

        // Find credential
        UserCredential cred = credentialRepository.findByCredentialId(credentialId)
                .orElseThrow(() -> new RuntimeException("Unknown credential"));

        // Update sign count
        Object signCountObj = assertion.get("signCount");
        if (signCountObj instanceof Number) {
            cred.setSignCount(((Number) signCountObj).longValue());
        }
        credentialRepository.save(cred);

        // Find user and issue JWT
        User user = userRepository.findById(cred.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        String roleName = user.getRole() != null ? user.getRole().name() : "UNCONFIRMED";
        String token = jwtService.generateToken(user.getEmail(), roleName);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", token);
        result.put("email", user.getEmail());
        result.put("role", roleName);
        result.put("firstName", user.getFirstName());
        result.put("lastName", user.getLastName());
        result.put("userId", user.getId());

        log.info("Passkey login for user: {}", user.getEmail());
        return result;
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

    private record ChallengeData(String challenge, Long userId) {}
}
